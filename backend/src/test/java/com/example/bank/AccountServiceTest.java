package com.example.bank;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class AccountServiceTest {

    @Autowired
    private AccountService accountService;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private AppUserRepository appUserRepository;

    @Autowired
    private TransactionRecordRepository transactionRepository;

    @BeforeEach
    void setUp() {
        transactionRepository.deleteAll();
        accountRepository.deleteAll();
        customerRepository.deleteAll();
        appUserRepository.deleteAll();
    }

    private AppUser createCustomer(String email) {
        AppUser user = new AppUser();
        user.setEmail(email);
        user.setRole(AppUser.Role.CUSTOMER);
        user.setEnabled(true);
        return appUserRepository.save(user);
    }

    private Customer createCustomerProfile(String email) {
        AppUser appUser = createCustomer(email);
        Customer customer = new Customer();
        customer.setAppUser(appUser);
        customer.setFullName("John Doe");
        customer.setPhoneNumber("1234567890");
        customer.setDateOfBirth(LocalDate.of(1990, 1, 1));
        customer.setAddress("123 Main St");
        customer.setCreatedAt(LocalDateTime.now());
        customer.setUpdatedAt(LocalDateTime.now());
        return customerRepository.save(customer);
    }

    private AppUser createManager(String email) {
        AppUser user = new AppUser();
        user.setEmail(email);
        user.setRole(AppUser.Role.MANAGER);
        user.setEnabled(true);
        return appUserRepository.save(user);
    }

    private AccountApplicationRequest request() {
        return new AccountApplicationRequest(Account.Type.SAVINGS, new BigDecimal("1000.00"));
    }

    @Test
    void applyForAccount_shouldCreatePendingApplication() {
        Customer customer = createCustomerProfile("cust@example.com");

        AccountResponse response = accountService.applyForAccount(request(), "cust@example.com");

        assertThat(response.id()).isNotNull();
        assertThat(response.accountNumber()).isNotNull();
        assertThat(response.accountNumber()).startsWith("CR");
        assertThat(response.accountNumber().length()).isLessThan(21);
        assertThat(response.accountType()).isEqualTo("SAVINGS");
        assertThat(response.balance()).isEqualByComparingTo("1000.00");
        assertThat(response.status()).isEqualTo("PENDING");
        assertThat(response.customerId()).isEqualTo(customer.getAppUser().getId());
        assertThat(response.customerEmail()).isEqualTo("cust@example.com");
        assertThat(response.customerName()).isEqualTo("John Doe");
        assertThat(response.createdAt()).isNotNull();
        assertThat(response.updatedAt()).isNotNull();
    }

    @Test
    void applyForAccount_shouldGenerateUniqueAccountNumbers() {
        createCustomerProfile("cust@example.com");

        AccountResponse first = accountService.applyForAccount(request(), "cust@example.com");
        AccountResponse second = accountService.applyForAccount(
                new AccountApplicationRequest(Account.Type.CURRENT, new BigDecimal("500.00")), "cust@example.com");

        assertThat(first.accountNumber()).isNotEqualTo(second.accountNumber());
        assertThat(second.accountType()).isEqualTo("CURRENT");
    }

    @Test
    void applyForAccount_shouldThrowWhenProfileMissing() {
        createCustomer("noprofile@example.com");

        assertThrows(org.springframework.web.server.ResponseStatusException.class,
                () -> accountService.applyForAccount(request(), "noprofile@example.com"));
    }

    @Test
    void listMyAccounts_shouldReturnOnlyOwnAccounts() {
        Customer customer = createCustomerProfile("cust@example.com");
        AppUser otherAppUser = createCustomer("other@example.com");
        Customer otherCustomer = new Customer();
        otherCustomer.setAppUser(otherAppUser);
        otherCustomer.setFullName("Other");
        otherCustomer.setPhoneNumber("0000000000");
        otherCustomer.setDateOfBirth(LocalDate.of(1991, 2, 2));
        otherCustomer.setAddress("Elsewhere");
        otherCustomer.setCreatedAt(LocalDateTime.now());
        otherCustomer.setUpdatedAt(LocalDateTime.now());
        customerRepository.save(otherCustomer);

        accountService.applyForAccount(request(), "cust@example.com");
        accountService.applyForAccount(request(), "cust@example.com");
        accountService.applyForAccount(request(), "other@example.com");

        List<AccountResponse> mine = accountService.listMyAccounts("cust@example.com");

        assertThat(mine).hasSize(2);
        assertThat(mine).allMatch(a -> a.customerId().equals(customer.getAppUser().getId()));
    }

    @Test
    void listAllAccounts_shouldReturnAllAccounts() {
        createCustomerProfile("cust@example.com");
        accountService.applyForAccount(request(), "cust@example.com");
        accountService.applyForAccount(request(), "cust@example.com");

        List<AccountResponse> all = accountService.listAllAccounts();

        assertThat(all).hasSize(2);
    }

    @Test
    void listPendingApplications_shouldReturnOnlyPending() {
        createCustomerProfile("cust@example.com");
        createManager("manager@example.com");
        AccountResponse pending = accountService.applyForAccount(request(), "cust@example.com");

        accountService.approveAccount(pending.id(), "manager@example.com");

        List<AccountResponse> pendingList = accountService.listPendingApplications();

        assertThat(pendingList).isEmpty();
    }

    @Test
    void approveAccount_shouldApprovePendingApplication() {
        createCustomerProfile("cust@example.com");
        createManager("manager@example.com");
        AccountResponse pending = accountService.applyForAccount(request(), "cust@example.com");
        AccountResponse approved = accountService.approveAccount(pending.id(), "manager@example.com");

        assertThat(approved.status()).isEqualTo("APPROVED");
        assertThat(approved.approvedBy()).isEqualTo("manager@example.com");
        assertThat(approved.updatedAt()).isNotNull();
    }

    @Test
    void activateAccount_shouldActivateApprovedAccount() {
        createCustomerProfile("cust@example.com");
        createManager("manager@example.com");
        AccountResponse approved = accountService.applyForAccount(request(), "cust@example.com");
        accountService.approveAccount(approved.id(), "manager@example.com");

        AccountResponse active = accountService.activateAccount(approved.id());

        assertThat(active.status()).isEqualTo("ACTIVE");
    }

    @Test
    void approveAccount_shouldRejectNonPending() {
        createCustomerProfile("cust@example.com");
        createManager("manager@example.com");
        AccountResponse rejected = accountService.applyForAccount(request(), "cust@example.com");
        accountService.rejectAccount(rejected.id(), "manager@example.com", "No reason");

        assertThrows(AccountOperationException.class,
                () -> accountService.approveAccount(rejected.id(), "manager@example.com"));
    }

    @Test
    void activateAccount_shouldRejectNonApproved() {
        createCustomerProfile("cust@example.com");
        AccountResponse pending = accountService.applyForAccount(request(), "cust@example.com");

        assertThrows(AccountOperationException.class,
                () -> accountService.activateAccount(pending.id()));
    }

    @Test
    void rejectAccount_shouldMarkRejected() {
        createCustomerProfile("cust@example.com");
        createManager("manager@example.com");
        AccountResponse pending = accountService.applyForAccount(request(), "cust@example.com");

        AccountResponse rejected = accountService.rejectAccount(pending.id(), "manager@example.com", "Insufficient documents");

        assertThat(rejected.status()).isEqualTo("REJECTED");
        assertThat(rejected.rejectionReason()).isEqualTo("Insufficient documents");
        assertThat(rejected.approvedBy()).isEqualTo("manager@example.com");
    }

    @Test
    void freezeAccount_shouldFreezeActiveAccount() {
        createCustomerProfile("cust@example.com");
        createManager("manager@example.com");
        AccountResponse approved = accountService.applyForAccount(request(), "cust@example.com");
        accountService.approveAccount(approved.id(), "manager@example.com");
        accountService.activateAccount(approved.id());

        AccountResponse frozen = accountService.freezeAccount(approved.id());

        assertThat(frozen.status()).isEqualTo("FROZEN");
    }

    @Test
    void unfreezeAccount_shouldUnfreezeFrozenAccount() {
        createCustomerProfile("cust@example.com");
        createManager("manager@example.com");
        AccountResponse approved = accountService.applyForAccount(request(), "cust@example.com");
        accountService.approveAccount(approved.id(), "manager@example.com");
        accountService.activateAccount(approved.id());
        accountService.freezeAccount(approved.id());

        AccountResponse unfrozen = accountService.unfreezeAccount(approved.id());

        assertThat(unfrozen.status()).isEqualTo("ACTIVE");
    }

    @Test
    void freezeAccount_shouldRejectNonActive() {
        createCustomerProfile("cust@example.com");
        AccountResponse pending = accountService.applyForAccount(request(), "cust@example.com");

        assertThrows(AccountOperationException.class,
                () -> accountService.freezeAccount(pending.id()));
    }

    @Test
    void unfreezeAccount_shouldRejectNonFrozen() {
        createCustomerProfile("cust@example.com");
        createManager("manager@example.com");
        AccountResponse approved = accountService.applyForAccount(request(), "cust@example.com");
        accountService.approveAccount(approved.id(), "manager@example.com");
        accountService.activateAccount(approved.id());

        assertThrows(AccountOperationException.class,
                () -> accountService.unfreezeAccount(approved.id()));
    }

    @Test
    void findAccount_shouldThrowWhenNotFound() {
        assertThrows(AccountNotFoundException.class, () -> accountService.freezeAccount(999L));
    }
}

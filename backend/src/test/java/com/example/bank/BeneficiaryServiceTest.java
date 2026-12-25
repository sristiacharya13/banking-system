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
class BeneficiaryServiceTest {

    @Autowired
    private BeneficiaryService beneficiaryService;

    @Autowired
    private BeneficiaryRepository beneficiaryRepository;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private AppUserRepository appUserRepository;

    @BeforeEach
    void setUp() {
        beneficiaryRepository.deleteAll();
        accountRepository.deleteAll();
        customerRepository.deleteAll();
        appUserRepository.deleteAll();
    }

    private AppUser createCustomer(String email) {
        return appUserRepository.findByEmailIgnoreCase(email).orElseGet(() -> {
            AppUser user = new AppUser();
            user.setEmail(email);
            user.setRole(AppUser.Role.CUSTOMER);
            user.setEnabled(true);
            return appUserRepository.save(user);
        });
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

    private Account createActiveAccount(String email) {
        AppUser appUser = createCustomer(email);
        Account account = new Account();
        account.setAccountNumber("CR1234567890");
        account.setType(Account.Type.SAVINGS);
        account.setBalance(new BigDecimal("1000.00"));
        account.setStatus(Account.Status.ACTIVE);
        account.setAppUser(appUser);
        account.setCreatedAt(LocalDateTime.now());
        account.setUpdatedAt(LocalDateTime.now());
        return accountRepository.save(account);
    }

    private AppUser createManager(String email) {
        AppUser user = new AppUser();
        user.setEmail(email);
        user.setRole(AppUser.Role.MANAGER);
        user.setEnabled(true);
        return appUserRepository.save(user);
    }

    private BeneficiaryRequest request() {
        return new BeneficiaryRequest(null, "Jane Beneficiary", "CR9999999999", "Bank X", "My Savings");
    }

    @Test
    void addBeneficiary_shouldCreatePendingWithWaitingPeriod() {
        Customer customer = createCustomerProfile("cust@example.com");
        Account account = createActiveAccount("cust@example.com");

        BeneficiaryRequest req = new BeneficiaryRequest(account.getId(), "Jane Beneficiary", "CR9999999999", "Bank X", "My Savings");
        BeneficiaryResponse res = beneficiaryService.addBeneficiary(req, "cust@example.com");

        assertThat(res.id()).isNotNull();
        assertThat(res.status()).isEqualTo("PENDING");
        assertThat(res.active()).isFalse();
        assertThat(res.waitingPeriodEndsAt()).isNotNull();
        assertThat(res.name()).isEqualTo("Jane Beneficiary");
        assertThat(res.accountId()).isEqualTo(account.getId());
    }

    @Test
    void listMyBeneficiaries_shouldReturnOnlyOwn() {
        Customer customer = createCustomerProfile("cust@example.com");
        Account account = createActiveAccount("cust@example.com");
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
        Account otherAccount = new Account();
        otherAccount.setAccountNumber("CR1111111111");
        otherAccount.setType(Account.Type.SAVINGS);
        otherAccount.setBalance(new BigDecimal("500.00"));
        otherAccount.setStatus(Account.Status.ACTIVE);
        otherAccount.setAppUser(otherAppUser);
        otherAccount.setCreatedAt(LocalDateTime.now());
        otherAccount.setUpdatedAt(LocalDateTime.now());
        accountRepository.save(otherAccount);

        beneficiaryService.addBeneficiary(new BeneficiaryRequest(account.getId(), "Jane", "CR9999999999", "Bank X", "n"), "cust@example.com");
        beneficiaryService.addBeneficiary(new BeneficiaryRequest(otherAccount.getId(), "OtherB", "CR8888888888", "Bank Y", "n"), "other@example.com");

        List<BeneficiaryResponse> mine = beneficiaryService.listMyBeneficiaries("cust@example.com");

        assertThat(mine).hasSize(1);
        assertThat(mine.get(0).name()).isEqualTo("Jane");
    }

    @Test
    void listAllBeneficiaries_shouldReturnAllForStaff() {
        Customer customer = createCustomerProfile("cust@example.com");
        Account account = createActiveAccount("cust@example.com");
        beneficiaryService.addBeneficiary(new BeneficiaryRequest(account.getId(), "Jane", "CR9999999999", "Bank X", "n"), "cust@example.com");

        List<BeneficiaryResponse> all = beneficiaryService.listAllBeneficiaries();

        assertThat(all).hasSize(1);
    }

    @Test
    void getBeneficiary_shouldReturnDetail() {
        Customer customer = createCustomerProfile("cust@example.com");
        Account account = createActiveAccount("cust@example.com");
        BeneficiaryResponse added = beneficiaryService.addBeneficiary(
                new BeneficiaryRequest(account.getId(), "Jane Beneficiary", "CR9999999999", "Bank X", "My Savings"), "cust@example.com");

        BeneficiaryResponse detail = beneficiaryService.getBeneficiary(added.id(), "cust@example.com");

        assertThat(detail.id()).isEqualTo(added.id());
        assertThat(detail.name()).isEqualTo("Jane Beneficiary");
        assertThat(detail.accountNumber()).isEqualTo(account.getAccountNumber());
        assertThat(detail.active()).isFalse();
    }

    @Test
    void updateBeneficiary_shouldEditPending() {
        Customer customer = createCustomerProfile("cust@example.com");
        Account account = createActiveAccount("cust@example.com");
        BeneficiaryResponse added = beneficiaryService.addBeneficiary(
                new BeneficiaryRequest(account.getId(), "Jane", "CR9999999999", "Bank X", "n"), "cust@example.com");

        BeneficiaryResponse updated = beneficiaryService.updateBeneficiary(added.id(),
                new BeneficiaryRequest(account.getId(), "Jane Updated", "CR8888888888", "Bank Y", "nick"), "cust@example.com");

        assertThat(updated.name()).isEqualTo("Jane Updated");
        assertThat(updated.beneficiaryAccountNumber()).isEqualTo("CR8888888888");
        assertThat(updated.nickname()).isEqualTo("nick");
    }

    @Test
    void deleteBeneficiary_shouldRemovePending() {
        Customer customer = createCustomerProfile("cust@example.com");
        Account account = createActiveAccount("cust@example.com");
        BeneficiaryResponse added = beneficiaryService.addBeneficiary(
                new BeneficiaryRequest(account.getId(), "Jane", "CR9999999999", "Bank X", "n"), "cust@example.com");

        beneficiaryService.deleteBeneficiary(added.id(), "cust@example.com");

        assertThat(beneficiaryRepository.findById(added.id())).isEmpty();
    }

    @Test
    void approveBeneficiary_shouldActivate() {
        createManager("manager@example.com");
        Customer customer = createCustomerProfile("cust@example.com");
        Account account = createActiveAccount("cust@example.com");
        BeneficiaryResponse added = beneficiaryService.addBeneficiary(
                new BeneficiaryRequest(account.getId(), "Jane", "CR9999999999", "Bank X", "n"), "cust@example.com");

        BeneficiaryResponse approved = beneficiaryService.approveBeneficiary(added.id(), "manager@example.com");

        assertThat(approved.status()).isEqualTo("APPROVED");
        assertThat(approved.active()).isTrue();
        assertThat(approved.verifiedBy()).isEqualTo("manager@example.com");
        assertThat(approved.verifiedAt()).isNotNull();
    }

    @Test
    void rejectBeneficiary_shouldMarkRejected() {
        createManager("manager@example.com");
        Customer customer = createCustomerProfile("cust@example.com");
        Account account = createActiveAccount("cust@example.com");
        BeneficiaryResponse added = beneficiaryService.addBeneficiary(
                new BeneficiaryRequest(account.getId(), "Jane", "CR9999999999", "Bank X", "n"), "cust@example.com");

        BeneficiaryResponse rejected = beneficiaryService.rejectBeneficiary(added.id(), "manager@example.com", "Invalid account");

        assertThat(rejected.status()).isEqualTo("REJECTED");
        assertThat(rejected.active()).isFalse();
        assertThat(rejected.verifiedBy()).isEqualTo("manager@example.com");
    }

    @Test
    void customer_cannotAccessOtherCustomerBeneficiary() {
        Customer customer = createCustomerProfile("cust@example.com");
        Account account = createActiveAccount("cust@example.com");
        BeneficiaryResponse added = beneficiaryService.addBeneficiary(
                new BeneficiaryRequest(account.getId(), "Jane", "CR9999999999", "Bank X", "n"), "cust@example.com");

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

        assertThrows(org.springframework.web.server.ResponseStatusException.class,
                () -> beneficiaryService.getBeneficiary(added.id(), "other@example.com"));
    }

    @Test
    void nonActiveAccount_cannotAddBeneficiary() {
        AppUser appUser = createCustomer("cust@example.com");
        Account frozen = new Account();
        frozen.setAccountNumber("CRFROZEN0001");
        frozen.setType(Account.Type.SAVINGS);
        frozen.setBalance(new BigDecimal("100.00"));
        frozen.setStatus(Account.Status.FROZEN);
        frozen.setAppUser(appUser);
        frozen.setCreatedAt(LocalDateTime.now());
        frozen.setUpdatedAt(LocalDateTime.now());
        accountRepository.save(frozen);

        assertThrows(org.springframework.web.server.ResponseStatusException.class,
                () -> beneficiaryService.addBeneficiary(
                        new BeneficiaryRequest(frozen.getId(), "Jane", "CR9999999999", "Bank X", "n"), "cust@example.com"));
    }
}

package com.example.bank;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@SpringBootTest
@Transactional
class BeneficiaryServiceTest {

    private static final String CUSTOMER = "cust@example.com";
    private static final String OTHER = "other@example.com";
    private static final String MANAGER = "manager@example.com";

    @Autowired private BeneficiaryService beneficiaryService;
    @Autowired private BeneficiaryRepository beneficiaryRepository;
    @Autowired private AccountRepository accountRepository;
    @Autowired private CustomerRepository customerRepository;
    @Autowired private AppUserRepository appUserRepository;

    @MockitoBean private VerificationService verification;
    @MockitoBean private OtpService otpService;

    private Account account;

    @BeforeEach
    void setUp() {
        beneficiaryRepository.deleteAll();
        accountRepository.deleteAll();
        customerRepository.deleteAll();
        appUserRepository.deleteAll();

        createCustomer(CUSTOMER);
        createUser(MANAGER, AppUser.Role.MANAGER);
        account = createAccount(CUSTOMER, "CR1234567890", Account.Status.ACTIVE);

        when(verification.verify(any(), any(), any()))
                .thenReturn(new VerificationService.Result(true, "Verified"));
        when(otpService.verify(any(), eq("123456"))).thenReturn(true);
    }

    private AppUser createUser(String email, AppUser.Role role) {
        AppUser user = new AppUser();
        user.setEmail(email);
        user.setRole(role);
        user.setEnabled(true);
        return appUserRepository.save(user);
    }

    private void createCustomer(String email) {
        Customer customer = new Customer();
        customer.setAppUser(createUser(email, AppUser.Role.CUSTOMER));
        customer.setFullName("John Doe");
        customer.setPhoneNumber("1234567890");
        customer.setDateOfBirth(LocalDate.of(1990, 1, 1));
        customer.setAddress("123 Main St");
        customer.setCreatedAt(LocalDateTime.now());
        customer.setUpdatedAt(LocalDateTime.now());
        customerRepository.save(customer);
    }

    private Account createAccount(String email, String number, Account.Status status) {
        Account a = new Account();
        a.setAccountNumber(number);
        a.setType(Account.Type.SAVINGS);
        a.setBalance(new BigDecimal("1000.00"));
        a.setStatus(status);
        a.setAppUser(appUserRepository.findByEmailIgnoreCase(email).orElseThrow());
        a.setCreatedAt(LocalDateTime.now());
        a.setUpdatedAt(LocalDateTime.now());
        return accountRepository.save(a);
    }

    private BeneficiaryRequest request(Account from, String name) {
        return new BeneficiaryRequest(from.getId(), name, "CR9999999999",
                "Bank X", "nick", "DEMO0000001");
    }

    private BeneficiaryResponse add() {
        BeneficiaryResponse res = beneficiaryService.addBeneficiary(request(account, "Jane"), CUSTOMER);
        beneficiaryRepository.flush();
        return res;
        //return beneficiaryService.addBeneficiary(request(account, "Jane"), CUSTOMER);
    }

    private BeneficiaryResponse addVerified() {
        //return beneficiaryService.confirmOtp(add().id(), "123456", CUSTOMER);
        BeneficiaryResponse res = beneficiaryService.confirmOtp(add().id(), "123456", CUSTOMER);
        beneficiaryRepository.flush();
        return res;
    }

    @Test
    void add_staysPendingAndSendsOtp() {
        BeneficiaryResponse res = add();

        assertThat(res.status()).isEqualTo("PENDING");
        assertThat(res.waitingPeriodEndsAt()).isNull();
        assertThat(res.active()).isFalse();
        verify(otpService).send(res.id(), CUSTOMER);
    }

    @Test
    void add_failedCheckIsRecorded() {
        when(verification.verify(any(), any(), any()))
                .thenReturn(new VerificationService.Result(false, "Name does not match"));

        BeneficiaryResponse res = add();

        assertThat(res.status()).isEqualTo("VERIFICATION_FAILED");
        assertThat(beneficiaryRepository.findById(res.id()).orElseThrow().getFailureReason())
                .isEqualTo("Name does not match");
    }

    @Test
    void correctOtp_verifiesAndStartsWaitingPeriod() {
        BeneficiaryResponse res = addVerified();

        assertThat(res.status()).isEqualTo("VERIFIED");
        assertThat(res.verifiedAt()).isNotNull();
        assertThat(res.waitingPeriodEndsAt()).isNotNull();
    }

    @Test
    void wrongOtp_staysPending() {
        Long id = add().id();

        assertThrows(AccountOperationException.class,
                () -> beneficiaryService.confirmOtp(id, "000000", CUSTOMER));
        assertThat(beneficiaryRepository.findById(id).orElseThrow().getStatus())
                .isEqualTo(Beneficiary.Status.PENDING);
    }

    @Test
    void manager_cannotApproveUnverified() {
        Long id = add().id();

        assertThrows(AccountOperationException.class,
                () -> beneficiaryService.approveBeneficiary(id, MANAGER));
    }

    @Test
    void manager_approvesVerified() {
        BeneficiaryResponse res =
                beneficiaryService.approveBeneficiary(addVerified().id(), MANAGER);

        assertThat(res.status()).isEqualTo("APPROVED");
        assertThat(res.active()).isTrue();
        assertThat(res.verifiedBy()).isEqualTo(MANAGER);
    }

    @Test
    void manager_rejectsVerified() {
        BeneficiaryResponse res = beneficiaryService.rejectBeneficiary(
                addVerified().id(), MANAGER, "Suspicious");

        assertThat(res.status()).isEqualTo("REJECTED");
        assertThat(res.waitingPeriodEndsAt()).isNull();
    }

    @Test
    void scheduler_approvesOnlyVerifiedAfterWaitingPeriod() {
        Long verified = addVerified().id();
        //Long pending = add().id();
        Long pending = beneficiaryService.addBeneficiary(new BeneficiaryRequest(account.getId(),
        "Jane", "CR7777777777", "Bank X", "nick", "DEMO0000001"), CUSTOMER).id();
        LocalDateTime past = LocalDateTime.now().minusMinutes(1);
        beneficiaryRepository.findById(verified).orElseThrow().setWaitingPeriodEndsAt(past);
        beneficiaryRepository.findById(pending).orElseThrow().setWaitingPeriodEndsAt(past);

        beneficiaryService.autoActivateWaitingPeriod();

        assertThat(beneficiaryRepository.findById(verified).orElseThrow().getStatus())
                .isEqualTo(Beneficiary.Status.APPROVED);
        assertThat(beneficiaryRepository.findById(pending).orElseThrow().getStatus())
                .isEqualTo(Beneficiary.Status.PENDING);
    }

    @Test
    void update_runsVerificationAgain() {
        Long id = add().id();

        BeneficiaryResponse res = beneficiaryService.updateBeneficiary(
                id, request(account, "Jane Updated"), CUSTOMER);

        assertThat(res.name()).isEqualTo("Jane Updated");
        verify(otpService, times(2)).send(id, CUSTOMER);
    }

    @Test
    void delete_removesPending() {
        Long id = add().id();

        beneficiaryService.deleteBeneficiary(id, CUSTOMER);

        assertThat(beneficiaryRepository.findById(id)).isEmpty();
        verify(otpService).clear(id);
    }

    @Test
    void lists_showOwnAndAll() {
        createCustomer(OTHER);
        Account otherAccount = createAccount(OTHER, "CR1111111111", Account.Status.ACTIVE);
        add();
        beneficiaryService.addBeneficiary(request(otherAccount, "OtherB"), OTHER);

        assertThat(beneficiaryService.listMyBeneficiaries(CUSTOMER)).hasSize(1);
        assertThat(beneficiaryService.listAllBeneficiaries()).hasSize(2);
    }

    @Test
    void otherCustomer_cannotView() {
        Long id = add().id();
        createCustomer(OTHER);

        assertThrows(ResponseStatusException.class,
                () -> beneficiaryService.getBeneficiary(id, OTHER));
    }

    @Test
    void frozenAccount_cannotAdd() {
        Account frozen = createAccount(CUSTOMER, "CRFROZEN0001", Account.Status.FROZEN);

        assertThrows(ResponseStatusException.class,
                () -> beneficiaryService.addBeneficiary(request(frozen, "Jane"), CUSTOMER));
    }
}
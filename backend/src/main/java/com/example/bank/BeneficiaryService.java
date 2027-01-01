package com.example.bank;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class BeneficiaryService {

    private final BeneficiaryRepository beneficiaries;
    private final AccountRepository accounts;
    private final AppUserRepository appUsers;
    private final CustomerRepository customers;

    private final VerificationService verification;
    private final OtpService otpService;

    @Value("${beneficiary.security.waiting-period-hours:24}")
    private int waitingPeriodHours;

    public BeneficiaryService(BeneficiaryRepository beneficiaries, AccountRepository accounts,
                              AppUserRepository appUsers, CustomerRepository customers,
                              VerificationService verification, OtpService otpService){
        this.beneficiaries = beneficiaries;
        this.accounts = accounts;
        this.appUsers = appUsers;
        this.customers = customers;
        this.verification=verification;
        this.otpService=otpService;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public BeneficiaryResponse addBeneficiary(BeneficiaryRequest request, String email) {
        AppUser appUser = appUsers.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated user not found"));
        Account account = accounts.findForUpdate(request.accountId())
                .orElseThrow(() -> new AccountNotFoundException("Account not found"));
        if (account.getAppUser() == null || !account.getAppUser().getId().equals(appUser.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied to this account");
        }
        if (account.getStatus() != Account.Status.ACTIVE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Beneficiaries can only be added to active accounts");
        }
        rejectDuplicate(account, request, -1L);

        LocalDateTime now = LocalDateTime.now();
        Beneficiary b = new Beneficiary();
        b.setAccount(account);
        b.setName(request.name());
        b.setAccountNumber(request.accountNumber().trim());
        b.setBankName(request.bankName());
        b.setNickname(request.nickname());
        b.setStatus(Beneficiary.Status.PENDING);
        //b.setWaitingPeriodEndsAt(now.plusHours(waitingPeriodHours));
        b.setIfsc(request.ifsc().trim().toUpperCase());
        b.setCreatedAt(now);
        b.setUpdatedAt(now);
        beneficiaries.save(b);
        runVerification(b,email);
        //return new BeneficiaryResponse(beneficiaries.save(b));
        return new BeneficiaryResponse(b);
    }

    @Transactional(readOnly = true)
    public List<BeneficiaryResponse> listMyBeneficiaries(String email) {
        AppUser appUser = appUsers.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated user not found"));
        List<Account> userAccounts = accounts.findByAppUser(appUser);
        return userAccounts.stream()
                .flatMap(a -> beneficiaries.findByAccount(a).stream())
                .map(BeneficiaryResponse::new)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<BeneficiaryResponse> listAllBeneficiaries() {
        return beneficiaries.findAll().stream()
                .map(BeneficiaryResponse::new)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<BeneficiaryResponse> listPendingBeneficiaries() {
        return beneficiaries.findByStatus(Beneficiary.Status.VERIFIED).stream()
                .map(BeneficiaryResponse::new)
                .toList();
    }

    @Transactional(readOnly = true)
    public BeneficiaryResponse getBeneficiary(Long id, String email) {
        Beneficiary b = beneficiaries.findById(id)
                .orElseThrow(() -> new BeneficiaryNotFoundException("Beneficiary not found"));
        checkOwnership(b, email);
        return new BeneficiaryResponse(b);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public BeneficiaryResponse updateBeneficiary(Long id, BeneficiaryRequest request, String email) {
        Beneficiary b = beneficiaries.findById(id)
                .orElseThrow(() -> new BeneficiaryNotFoundException("Beneficiary not found"));
        checkOwnership(b, email);
        if (b.getStatus() != Beneficiary.Status.PENDING && b.getStatus()!=Beneficiary.Status.VERIFICATION_FAILED) {
            //throw new AccountOperationException("Only pending beneficiaries can be edited");
            throw new AccountOperationException("This beneficiary can no longer be edited");
        }

        Account account = accounts.findForUpdate(request.accountId())
                .orElseThrow(() -> new AccountNotFoundException("Account not found"));
        AppUser appUser = appUsers.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated user not found"));
        if (account.getAppUser() == null || !account.getAppUser().getId().equals(appUser.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied to this account");
        }
        if (account.getStatus() != Account.Status.ACTIVE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Beneficiaries can only be added to active accounts");
        }
        rejectDuplicate(account, request, id);
        b.setAccount(account);
        b.setName(request.name());
        b.setAccountNumber(request.accountNumber().trim());
        b.setBankName(request.bankName());
        b.setNickname(request.nickname());
        //b.setWaitingPeriodEndsAt(LocalDateTime.now().plusHours(waitingPeriodHours));
        b.setIfsc(request.ifsc().trim().toUpperCase());
        b.setUpdatedAt(LocalDateTime.now());
        runVerification(b,email);
        //return new BeneficiaryResponse(beneficiaries.save(b));
        return new BeneficiaryResponse(b);
    }

    @Transactional
    public void deleteBeneficiary(Long id, String email) {
        Beneficiary b = beneficiaries.findById(id)
                .orElseThrow(() -> new BeneficiaryNotFoundException("Beneficiary not found"));
        checkOwnership(b, email);
        //if (b.getStatus() != Beneficiary.Status.PENDING) {
        if (b.getStatus() == Beneficiary.Status.APPROVED || b.getStatus() == Beneficiary.Status.REJECTED) {
            throw new AccountOperationException("Only pending beneficiaries can be deleted");
        }
        otpService.clear(id);
        beneficiaries.delete(b);
    }

    @Transactional
    public BeneficiaryResponse approveBeneficiary(Long id, String managerEmail) {
        AppUser manager = appUsers.findByEmailIgnoreCase(managerEmail)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated user not found"));
        Beneficiary b = beneficiaries.findById(id)
                .orElseThrow(() -> new BeneficiaryNotFoundException("Beneficiary not found"));
        if (b.getStatus() != Beneficiary.Status.VERIFIED) {
            throw new AccountOperationException("Only verified beneficiaries can be approved");
        }
        b.setStatus(Beneficiary.Status.APPROVED);
        //b.setVerifiedAt(LocalDateTime.now());
        b.setVerifiedBy(manager);
        b.setWaitingPeriodEndsAt(null);
        b.setUpdatedAt(LocalDateTime.now());
        return new BeneficiaryResponse(beneficiaries.save(b));
    }

    @Transactional
    public BeneficiaryResponse rejectBeneficiary(Long id, String managerEmail, String reason) {
        AppUser manager = appUsers.findByEmailIgnoreCase(managerEmail)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated user not found"));
        Beneficiary b = beneficiaries.findById(id)
                .orElseThrow(() -> new BeneficiaryNotFoundException("Beneficiary not found"));
        if (b.getStatus() != Beneficiary.Status.VERIFIED) {
            throw new AccountOperationException("Only verified beneficiaries can be rejected");
        }
        b.setStatus(Beneficiary.Status.REJECTED);
        //b.setVerifiedAt(LocalDateTime.now());
        b.setVerifiedBy(manager);
        b.setFailureReason(reason);
        b.setWaitingPeriodEndsAt(null);
        b.setUpdatedAt(LocalDateTime.now());
        //return new BeneficiaryResponse(beneficiaries.save(b));
        return new BeneficiaryResponse(b);
    }

    // @Transactional
    // @Scheduled(fixedDelayString = "${beneficiary.security.waiting-period-check-minutes:60}",timeUnit = TimeUnit.MINUTES)
    // public void autoActivateWaitingPeriod() {
    //     LocalDateTime now = LocalDateTime.now();
    //     List<Beneficiary> due = beneficiaries.findByWaitingPeriodEndsAtBeforeAndStatus(now, Beneficiary.Status.PENDING);
    //     for (Beneficiary b : due) {
    //         b.setStatus(Beneficiary.Status.APPROVED);
    //         b.setVerifiedAt(now);
    //         b.setVerifiedBy(null);
    //         b.setWaitingPeriodEndsAt(null);
    //         b.setUpdatedAt(now);
    //         beneficiaries.save(b);
    //     }
    // }
    @Transactional
    @Scheduled(fixedDelayString = "${beneficiary.security.waiting-period-check-minutes:60}",
        timeUnit = TimeUnit.MINUTES)
    public void autoActivateWaitingPeriod() {
        LocalDateTime now = LocalDateTime.now();
        for (Beneficiary b : beneficiaries.findByWaitingPeriodEndsAtBeforeAndStatus(
                now, Beneficiary.Status.VERIFIED)) {
            b.setStatus(Beneficiary.Status.APPROVED);
            b.setWaitingPeriodEndsAt(null);
            b.setUpdatedAt(now);
        }
    }

    private void runVerification(Beneficiary b, String email) {
        var result = verification.verify(b.getIfsc(), b.getAccountNumber(), b.getName());
        if (result.passed()) {
            b.setStatus(Beneficiary.Status.PENDING);
            b.setFailureReason(null);
            otpService.send(b.getId(), email);
        } else {
            b.setStatus(Beneficiary.Status.VERIFICATION_FAILED);
            b.setFailureReason(result.message());
        }
    }

    // noRollbackFor keeps the failed-attempt count
    @Transactional(noRollbackFor = AccountOperationException.class)
    public BeneficiaryResponse confirmOtp(Long id, String otp, String email) {
        Beneficiary b = pendingOwned(id, email);
        if (!otpService.verify(id, otp)) {
            throw new AccountOperationException("Invalid or expired OTP");
        }
        LocalDateTime now = LocalDateTime.now();
        b.setStatus(Beneficiary.Status.VERIFIED);
        b.setVerifiedAt(now);
        b.setWaitingPeriodEndsAt(now.plusHours(waitingPeriodHours));
        b.setUpdatedAt(now);
        return new BeneficiaryResponse(b);
    }

    @Transactional
    public void resendOtp(Long id, String email) {
        pendingOwned(id, email);
        if (otpService.recentlySent(id)) {
            throw new AccountOperationException("Wait a minute before requesting another OTP");
        }
        otpService.send(id, email);
    }

    private Beneficiary pendingOwned(Long id, String email) {
        Beneficiary b = beneficiaries.findById(id)
            .orElseThrow(() -> new BeneficiaryNotFoundException("Beneficiary not found"));
        checkOwnership(b, email);
        // rows without an IFSC were never verified
        if (b.getStatus() != Beneficiary.Status.PENDING || b.getIfsc() == null) {
            throw new AccountOperationException("This beneficiary is not awaiting an OTP");
        }
        return b;
    }

    private void checkOwnership(Beneficiary b, String email) {
        AppUser appUser = appUsers.findByEmailIgnoreCase(email).orElse(null);
        if (appUser == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated user not found");
        }
        boolean isStaff = appUser.getRole() == AppUser.Role.ADMIN
                || appUser.getRole() == AppUser.Role.MANAGER || appUser.getRole() == AppUser.Role.TELLER;
        if (!isStaff) {
            if (b.getAccount() == null || b.getAccount().getAppUser() == null
                    || !b.getAccount().getAppUser().getId().equals(appUser.getId())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied to this beneficiary");
            }
        }
    }
    private void rejectDuplicate(Account account, BeneficiaryRequest request, Long ownId) {
        if (beneficiaries.existsByAccountAndAccountNumberAndIfscAndStatusNotAndIdNot(
                account, request.accountNumber().trim(), request.ifsc().trim().toUpperCase(),
                Beneficiary.Status.REJECTED, ownId)) {
            throw new AccountOperationException("This beneficiary is already added");
        }
    }
}

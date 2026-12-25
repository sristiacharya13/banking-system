package com.example.bank;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class BeneficiaryService {

    private final BeneficiaryRepository beneficiaries;
    private final AccountRepository accounts;
    private final AppUserRepository appUsers;
    private final CustomerRepository customers;

    @Value("${beneficiary.security.waiting-period-hours:24}")
    private int waitingPeriodHours;

    public BeneficiaryService(BeneficiaryRepository beneficiaries, AccountRepository accounts,
                              AppUserRepository appUsers, CustomerRepository customers) {
        this.beneficiaries = beneficiaries;
        this.accounts = accounts;
        this.appUsers = appUsers;
        this.customers = customers;
    }

    @Transactional
    public BeneficiaryResponse addBeneficiary(BeneficiaryRequest request, String email) {
        AppUser appUser = appUsers.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated user not found"));
        Account account = accounts.findById(request.accountId())
                .orElseThrow(() -> new AccountNotFoundException("Account not found"));
        if (account.getAppUser() == null || !account.getAppUser().getId().equals(appUser.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied to this account");
        }
        if (account.getStatus() != Account.Status.ACTIVE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Beneficiaries can only be added to active accounts");
        }

        LocalDateTime now = LocalDateTime.now();
        Beneficiary b = new Beneficiary();
        b.setAccount(account);
        b.setName(request.name());
        b.setAccountNumber(request.accountNumber());
        b.setBankName(request.bankName());
        b.setNickname(request.nickname());
        b.setStatus(Beneficiary.Status.PENDING);
        b.setWaitingPeriodEndsAt(now.plusHours(waitingPeriodHours));
        b.setCreatedAt(now);
        b.setUpdatedAt(now);
        return new BeneficiaryResponse(beneficiaries.save(b));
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
        return beneficiaries.findByStatus(Beneficiary.Status.PENDING).stream()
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

    @Transactional
    public BeneficiaryResponse updateBeneficiary(Long id, BeneficiaryRequest request, String email) {
        Beneficiary b = beneficiaries.findById(id)
                .orElseThrow(() -> new BeneficiaryNotFoundException("Beneficiary not found"));
        checkOwnership(b, email);
        if (b.getStatus() != Beneficiary.Status.PENDING) {
            throw new AccountOperationException("Only pending beneficiaries can be edited");
        }

        Account account = accounts.findById(request.accountId())
                .orElseThrow(() -> new AccountNotFoundException("Account not found"));
        AppUser appUser = appUsers.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated user not found"));
        if (account.getAppUser() == null || !account.getAppUser().getId().equals(appUser.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied to this account");
        }
        if (account.getStatus() != Account.Status.ACTIVE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Beneficiaries can only be added to active accounts");
        }

        b.setAccount(account);
        b.setName(request.name());
        b.setAccountNumber(request.accountNumber());
        b.setBankName(request.bankName());
        b.setNickname(request.nickname());
        b.setWaitingPeriodEndsAt(LocalDateTime.now().plusHours(waitingPeriodHours));
        b.setUpdatedAt(LocalDateTime.now());
        return new BeneficiaryResponse(beneficiaries.save(b));
    }

    @Transactional
    public void deleteBeneficiary(Long id, String email) {
        Beneficiary b = beneficiaries.findById(id)
                .orElseThrow(() -> new BeneficiaryNotFoundException("Beneficiary not found"));
        checkOwnership(b, email);
        if (b.getStatus() != Beneficiary.Status.PENDING) {
            throw new AccountOperationException("Only pending beneficiaries can be deleted");
        }
        beneficiaries.delete(b);
    }

    @Transactional
    public BeneficiaryResponse approveBeneficiary(Long id, String managerEmail) {
        AppUser manager = appUsers.findByEmailIgnoreCase(managerEmail)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated user not found"));
        Beneficiary b = beneficiaries.findById(id)
                .orElseThrow(() -> new BeneficiaryNotFoundException("Beneficiary not found"));
        if (b.getStatus() != Beneficiary.Status.PENDING) {
            throw new AccountOperationException("Only pending beneficiaries can be approved");
        }
        b.setStatus(Beneficiary.Status.APPROVED);
        b.setVerifiedAt(LocalDateTime.now());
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
        if (b.getStatus() != Beneficiary.Status.PENDING) {
            throw new AccountOperationException("Only pending beneficiaries can be rejected");
        }
        b.setStatus(Beneficiary.Status.REJECTED);
        b.setVerifiedAt(LocalDateTime.now());
        b.setVerifiedBy(manager);
        b.setUpdatedAt(LocalDateTime.now());
        return new BeneficiaryResponse(beneficiaries.save(b));
    }

    @Transactional
    @Scheduled(fixedDelayString = "${beneficiary.security.waiting-period-check-minutes:60}")
    public void autoActivateWaitingPeriod() {
        LocalDateTime now = LocalDateTime.now();
        List<Beneficiary> due = beneficiaries.findByWaitingPeriodEndsAtBeforeAndStatus(now, Beneficiary.Status.PENDING);
        for (Beneficiary b : due) {
            b.setStatus(Beneficiary.Status.APPROVED);
            b.setVerifiedAt(now);
            b.setVerifiedBy(null);
            b.setWaitingPeriodEndsAt(null);
            b.setUpdatedAt(now);
            beneficiaries.save(b);
        }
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
}

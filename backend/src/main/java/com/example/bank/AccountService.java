package com.example.bank;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AccountService {

    private final AccountRepository accounts;
    private final CustomerRepository customers;
    private final AppUserRepository appUsers;

    public AccountService(AccountRepository accounts, CustomerRepository customers, AppUserRepository appUsers) {
        this.accounts = accounts;
        this.customers = customers;
        this.appUsers = appUsers;
    }

    @Transactional
    public AccountResponse applyForAccount(AccountApplicationRequest request, String email) {
        AppUser appUser = appUsers.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated user not found"));
        Customer customer = customers.findByAppUser(appUser)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Customer profile not found"));

        Account account = new Account();
        account.setAccountNumber(generateAccountNumber());
        account.setType(request.accountType());
        account.setBalance(request.initialDeposit());
        account.setStatus(Account.Status.PENDING);
        account.setAppUser(appUser);
        LocalDateTime now = LocalDateTime.now();
        account.setCreatedAt(now);
        account.setUpdatedAt(now);
        return toResponse(accounts.save(account));
    }

    @Transactional(readOnly = true)
    public List<AccountResponse> listMyAccounts(String email) {
        AppUser appUser = appUsers.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated user not found"));
        return accounts.findByAppUser(appUser).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AccountResponse> listAllAccounts() {
        return accounts.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AccountResponse> listPendingApplications() {
        return accounts.findByStatus(Account.Status.PENDING).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public AccountResponse approveAccount(Long id, String managerEmail) {
        AppUser manager = appUsers.findByEmailIgnoreCase(managerEmail)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated user not found"));
        Account account = findAccount(id);
        if (account.getStatus() != Account.Status.PENDING) {
            throw new AccountOperationException("Only pending applications can be approved");
        }
        account.setStatus(Account.Status.APPROVED);
        account.setApprovedBy(manager);
        account.setUpdatedAt(LocalDateTime.now());
        return toResponse(accounts.save(account));
    }

    @Transactional
    public AccountResponse activateAccount(Long id) {
        Account account = findAccount(id);
        if (account.getStatus() != Account.Status.APPROVED) {
            throw new AccountOperationException("Only approved accounts can be activated");
        }
        account.setStatus(Account.Status.ACTIVE);
        account.setUpdatedAt(LocalDateTime.now());
        return toResponse(accounts.save(account));
    }

    @Transactional
    public AccountResponse rejectAccount(Long id, String managerEmail, String reason) {
        AppUser manager = appUsers.findByEmailIgnoreCase(managerEmail)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated user not found"));
        Account account = findAccount(id);
        if (account.getStatus() != Account.Status.PENDING) {
            throw new AccountOperationException("Only pending applications can be rejected");
        }
        account.setStatus(Account.Status.REJECTED);
        account.setApprovedBy(manager);
        account.setRejectionReason(reason);
        account.setUpdatedAt(LocalDateTime.now());
        return toResponse(accounts.save(account));
    }

    @Transactional
    public AccountResponse freezeAccount(Long id) {
        Account account = findAccount(id);
        if (account.getStatus() != Account.Status.ACTIVE) {
            throw new AccountOperationException("Only active accounts can be frozen");
        }
        account.setStatus(Account.Status.FROZEN);
        account.setUpdatedAt(LocalDateTime.now());
        return toResponse(accounts.save(account));
    }

    @Transactional
    public AccountResponse unfreezeAccount(Long id) {
        Account account = findAccount(id);
        if (account.getStatus() != Account.Status.FROZEN) {
            throw new AccountOperationException("Only frozen accounts can be unfrozen");
        }
        account.setStatus(Account.Status.ACTIVE);
        account.setUpdatedAt(LocalDateTime.now());
        return toResponse(accounts.save(account));
    }

    private AccountResponse toResponse(Account account) {
        String customerName = null;
        if (account.getAppUser() != null) {
            Customer customer = customers.findByAppUser(account.getAppUser()).orElse(null);
            if (customer != null) {
                customerName = customer.getFullName();
            }
        }
        return new AccountResponse(account, customerName);
    }

    private Account findAccount(Long id) {
        return accounts.findById(id)
                .orElseThrow(() -> new AccountNotFoundException("Account not found"));
    }

    private String generateAccountNumber() {
        for (int i = 0; i < 10; i++) {
            String number = "CR" + System.currentTimeMillis() + String.format("%02d", ThreadLocalRandom.current().nextInt(100));
            if (!accounts.existsByAccountNumber(number)) {
                return number;
            }
        }
        throw new AccountOperationException("Failed to generate a unique account number");
    }
}

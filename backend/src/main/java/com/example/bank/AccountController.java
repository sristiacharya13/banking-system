package com.example.bank;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/accounts")
public class AccountController {

    private final AccountService accountService;

    public AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    @PostMapping("/apply")
    @PreAuthorize("hasRole('CUSTOMER')")
    public AccountResponse apply(@Valid @RequestBody AccountApplicationRequest request, Authentication auth) {
        return accountService.applyForAccount(request, auth.getName());
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('CUSTOMER')")
    public List<AccountResponse> listMyAccounts(Authentication auth) {
        return accountService.listMyAccounts(auth.getName());
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('MANAGER', 'TELLER', 'ADMIN')")
    public List<AccountResponse> listAllAccounts() {
        return accountService.listAllAccounts();
    }

    @GetMapping("/pending")
    @PreAuthorize("hasRole('MANAGER')")
    public List<AccountResponse> listPendingApplications() {
        return accountService.listPendingApplications();
    }

    @PutMapping("/{id}/approve")
    @PreAuthorize("hasRole('MANAGER')")
    public AccountResponse approveAccount(@PathVariable Long id, Authentication auth) {
        return accountService.approveAccount(id, auth.getName());
    }

    @PutMapping("/{id}/activate")
    @PreAuthorize("hasRole('MANAGER')")
    public AccountResponse activateAccount(@PathVariable Long id) {
        return accountService.activateAccount(id);
    }

    @PutMapping("/{id}/reject")
    @PreAuthorize("hasRole('MANAGER')")
    public AccountResponse rejectAccount(@PathVariable Long id, @RequestBody AccountDecisionRequest request, Authentication auth) {
        return accountService.rejectAccount(id, auth.getName(), request.rejectionReason());
    }

    @PutMapping("/{id}/freeze")
    @PreAuthorize("hasAnyRole('MANAGER', 'TELLER')")
    public AccountResponse freezeAccount(@PathVariable Long id) {
        return accountService.freezeAccount(id);
    }

    @PutMapping("/{id}/unfreeze")
    @PreAuthorize("hasAnyRole('MANAGER', 'TELLER')")
    public AccountResponse unfreezeAccount(@PathVariable Long id) {
        return accountService.unfreezeAccount(id);
    }
}

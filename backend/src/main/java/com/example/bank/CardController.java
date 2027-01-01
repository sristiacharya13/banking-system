package com.example.bank;

import java.math.BigDecimal;
import java.util.List;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/cards")
public class CardController {
    record NewCard(@NotNull Long accountId) {}
    record Rejection(@Size(max = 255) String reason) {}
    record Otp(@NotNull @Pattern(regexp = "\\d{6}") String otp) {}
    record Limits(@NotNull @DecimalMin("0") @DecimalMax("50000") BigDecimal atm,
                  @NotNull @DecimalMin("0") @DecimalMax("100000") BigDecimal pos,
                  @NotNull @DecimalMin("0") @DecimalMax("100000") BigDecimal online) {}

    private final CardService service;

    public CardController(CardService service) { this.service = service; }

    @PostMapping
    @PreAuthorize("hasRole('CUSTOMER')")
    public CardService.View request(@Valid @RequestBody NewCard body, Authentication auth) {
        return service.request(body.accountId(), auth.getName());
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('CUSTOMER')")
    public List<CardService.View> mine(Authentication auth) { return service.mine(auth.getName()); }

    @GetMapping
    @PreAuthorize("hasRole('MANAGER')")
    public List<CardService.View> all() { return service.all(); }

    @PutMapping("/{id}/approve")
    @PreAuthorize("hasRole('MANAGER')")
    public CardService.View approve(@PathVariable Long id, Authentication auth) {
        return service.approve(id, auth.getName());
    }

    @PutMapping("/{id}/reject")
    @PreAuthorize("hasRole('MANAGER')")
    public CardService.View reject(@PathVariable Long id, @Valid @RequestBody Rejection body,
            Authentication auth) {
        return service.reject(id, body.reason(), auth.getName());
    }

    @PostMapping("/{id}/activation-otp")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<Void> otp(@PathVariable Long id, Authentication auth) {
        service.sendActivationOtp(id, auth.getName());
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{id}/activate")
    @PreAuthorize("hasRole('CUSTOMER')")
    public CardService.View activate(@PathVariable Long id, @Valid @RequestBody Otp body,
            Authentication auth) {
        return service.activate(id, body.otp(), auth.getName());
    }

    @PutMapping("/{id}/freeze")
    @PreAuthorize("hasRole('CUSTOMER')")
    public CardService.View freeze(@PathVariable Long id, Authentication auth) {
        return service.freeze(id, auth.getName());
    }

    @PutMapping("/{id}/unfreeze")
    @PreAuthorize("hasRole('CUSTOMER')")
    public CardService.View unfreeze(@PathVariable Long id, Authentication auth) {
        return service.unfreeze(id, auth.getName());
    }

    @PutMapping("/{id}/block")
    @PreAuthorize("hasRole('CUSTOMER')")
    public CardService.View block(@PathVariable Long id, Authentication auth) {
        return service.block(id, auth.getName());
    }

    @PostMapping("/{id}/replace")
    @PreAuthorize("hasRole('CUSTOMER')")
    public CardService.View replace(@PathVariable Long id, Authentication auth) {
        return service.replace(id, auth.getName());
    }

    @PutMapping("/{id}/limits")
    @PreAuthorize("hasRole('CUSTOMER')")
    public CardService.View limits(@PathVariable Long id, @Valid @RequestBody Limits body,
            Authentication auth) {
        return service.limits(id, body.atm(), body.pos(), body.online(), auth.getName());
    }
}
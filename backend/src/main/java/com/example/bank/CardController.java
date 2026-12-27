package com.example.bank;

import java.util.List;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/cards")
public class CardController {
    record NewCard(@NotNull Long accountId) {}
    record Rejection(@Size(max = 255) String reason) {}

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

    @PutMapping("/{id}/activate")
    @PreAuthorize("hasRole('CUSTOMER')")
    public CardService.View activate(@PathVariable Long id, Authentication auth) {
        return service.activate(id, auth.getName());
    }
}
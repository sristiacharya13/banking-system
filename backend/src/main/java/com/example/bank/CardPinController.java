package com.example.bank;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/cards/{id}/pin")
@PreAuthorize("hasRole('CUSTOMER')")
public class CardPinController {
    record SetPin(@NotNull @Pattern(regexp = "\\d{6}") String otp,
                  @NotNull @Pattern(regexp = "\\d{4}") String pin,
                  @NotNull @Pattern(regexp = "\\d{4}") String confirmPin) {}

    private final CardPinService service;

    public CardPinController(CardPinService service) { this.service = service; }

    @GetMapping
    public CardPinService.PinStatus status(@PathVariable Long id, Authentication auth) {
        return service.status(id, auth.getName());
    }

    @PostMapping("/otp")
    public ResponseEntity<Void> otp(@PathVariable Long id, Authentication auth) {
        service.sendOtp(id, auth.getName());
        return ResponseEntity.noContent().build();
    }

    @PutMapping
    public ResponseEntity<Void> set(@PathVariable Long id, @Valid @RequestBody SetPin body,
            Authentication auth) {
        service.setPin(id, body.otp(), body.pin(), body.confirmPin(), auth.getName());
        return ResponseEntity.noContent().build();
    }
}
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
@RequestMapping("/api/transfers/upi")
@PreAuthorize("hasRole('CUSTOMER')")
public class UpiController {
    record Link(@NotNull @Pattern(regexp = "[a-zA-Z0-9._-]{3,30}") String handle,
                @NotNull Long accountId) {}
    record SetPin(@NotNull @Pattern(regexp = "\\d{6}") String otp,
                  @NotNull @Pattern(regexp = "\\d{6}") String pin,
                  @NotNull @Pattern(regexp = "\\d{6}") String confirmPin) {}
    record Pay(@NotBlank @Size(max = 50) String vpa,
               @NotNull @DecimalMin("1.00") @DecimalMax("100000")
               @Digits(integer = 6, fraction = 2) BigDecimal amount,
               @Size(max = 100) String note,
               @NotNull @Pattern(regexp = "\\d{6}") String pin,
               @NotBlank @Size(max = 100) String idempotencyKey) {}

    private final UpiService service;

    public UpiController(UpiService service) { this.service = service; }

    @GetMapping("/me")
    public UpiService.Profile me(Authentication auth) { return service.profile(auth.getName()); }

    @PostMapping("/id")
    public UpiService.Profile link(@Valid @RequestBody Link body, Authentication auth) {
        service.link(body.handle(), body.accountId(), auth.getName());
        return service.profile(auth.getName());
    }

    @PostMapping("/pin/otp")
    public ResponseEntity<Void> pinOtp(Authentication auth) {
        service.sendPinOtp(auth.getName());
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/pin")
    public UpiService.Profile setPin(@Valid @RequestBody SetPin body, Authentication auth) {
        service.setPin(body.otp(), body.pin(), body.confirmPin(), auth.getName());
        return service.profile(auth.getName());
    }

    @GetMapping("/lookup")
    public UpiService.Payee lookup(@RequestParam("vpa") String vpa) { return service.lookup(vpa); }

    @GetMapping
    public List<UpiService.Item> history(Authentication auth) {
        return service.history(auth.getName());
    }

    @PostMapping("/pay")
    public UpiService.Result pay(@Valid @RequestBody Pay body, Authentication auth) {
        return service.pay(body.vpa(), body.amount(), body.note(), body.pin(),
                body.idempotencyKey(), auth.getName());
    }
}
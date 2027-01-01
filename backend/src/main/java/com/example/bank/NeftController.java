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
@RequestMapping("/api/transfers/neft")
@PreAuthorize("hasRole('CUSTOMER')")
public class NeftController {
    record OtpRequest(@NotNull Long beneficiaryId,
            @NotNull @DecimalMin("1.00") @Digits(integer = 15, fraction = 2) BigDecimal amount) {}
    record NeftRequest(@NotNull Long beneficiaryId,
            @NotNull @DecimalMin("1.00") @Digits(integer = 15, fraction = 2) BigDecimal amount,
            @Size(max = 100) String note,
            @NotBlank @Size(max = 100) String idempotencyKey,
            @NotNull @Pattern(regexp = "\\d{6}") String otp) {}

    private final NeftService service;

    public NeftController(NeftService service) { this.service = service; }

    @GetMapping("/payees")
    public List<NeftService.Payee> payees(Authentication auth) {
        return service.payees(auth.getName());
    }

    @GetMapping
    public List<NeftService.Item> history(Authentication auth) {
        return service.history(auth.getName());
    }

    @PostMapping("/otp")
    public ResponseEntity<Void> otp(@Valid @RequestBody OtpRequest body, Authentication auth) {
        service.sendOtp(body.beneficiaryId(), body.amount(), auth.getName());
        return ResponseEntity.noContent().build();
    }

    @PostMapping
    public NeftService.Result submit(@Valid @RequestBody NeftRequest body, Authentication auth) {
        return service.submit(body.beneficiaryId(), body.amount(), body.note(),
                body.idempotencyKey(), body.otp(), auth.getName());
    }
}
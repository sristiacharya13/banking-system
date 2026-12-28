package com.example.bank;

import java.math.BigDecimal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/transfers")
public class TransferController {
    record SelfTransfer(@NotNull Long fromAccountId, @NotNull Long toAccountId,
            @NotNull @DecimalMin("1.00") @Digits(integer = 15, fraction = 2) BigDecimal amount,
            @Size(max = 100) String note,
            @NotBlank @Size(max = 100) String idempotencyKey) {}

    private final TransferService service;

    public TransferController(TransferService service) { this.service = service; }

    @PostMapping("/self")
    @PreAuthorize("hasRole('CUSTOMER')")
    public TransferService.Result self(@Valid @RequestBody SelfTransfer body, Authentication auth) {
        return service.self(body.fromAccountId(), body.toAccountId(), body.amount(),
                body.note(), body.idempotencyKey(), auth.getName());
    }
}
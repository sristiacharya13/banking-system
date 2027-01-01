package com.example.bank;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

public record AccountApplicationRequest(
        @NotNull(message = "Account type is required")
        Account.Type accountType,

        @NotNull(message = "Initial deposit is required")
        @DecimalMin(value = "0.0", inclusive = false, message = "Initial deposit must be greater than zero")
        BigDecimal initialDeposit
) {
}

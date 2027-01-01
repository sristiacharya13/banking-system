package com.example.bank;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record BeneficiaryRequest(
        @NotNull(message = "Account ID is required")
        Long accountId,

        @NotBlank(message = "Beneficiary name is required")
        @Size(max = 100, message = "Name must be at most 100 characters")
        String name,

        @NotBlank(message = "Beneficiary account number is required")
        @Size(max = 30, message = "Account number must be at most 30 characters")
        String accountNumber,

        @Size(max = 100, message = "Bank name must be at most 100 characters")
        String bankName,

        @Size(max = 100, message = "Nickname must be at most 100 characters")
        String nickname,

        @NotBlank(message="IFSC is required")
        @Size(max=11)
        String ifsc
) {
}

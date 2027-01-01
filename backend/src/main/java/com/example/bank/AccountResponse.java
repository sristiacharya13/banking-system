package com.example.bank;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record AccountResponse(
        Long id,
        String accountNumber,
        String accountType,
        BigDecimal balance,
        String status,
        Long customerId,
        String customerEmail,
        String customerName,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        String approvedBy,
        String rejectionReason
) {
    public AccountResponse(Account account, String customerName) {
        this(
                account.getId(),
                account.getAccountNumber(),
                account.getType() != null ? account.getType().name() : null,
                account.getBalance(),
                account.getStatus() != null ? account.getStatus().name() : null,
                account.getAppUser() != null ? account.getAppUser().getId() : null,
                account.getAppUser() != null ? account.getAppUser().getEmail() : null,
                customerName,
                account.getCreatedAt(),
                account.getUpdatedAt(),
                account.getApprovedBy() != null ? account.getApprovedBy().getEmail() : null,
                account.getRejectionReason()
        );
    }
}

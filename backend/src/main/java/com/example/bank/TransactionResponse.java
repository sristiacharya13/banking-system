package com.example.bank;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record TransactionResponse(
        Long id,
        String transactionNumber,
        Long accountId,
        String accountNumber,
        String type,
        BigDecimal amount,
        BigDecimal balanceAfter,
        String description,
        LocalDateTime createdAt,
        String createdBy
) {
    public TransactionResponse(TransactionRecord tx) {
        this(
                tx.getId(),
                tx.getTransactionNumber(),
                tx.getAccount() != null ? tx.getAccount().getId() : null,
                tx.getAccount() != null ? tx.getAccount().getAccountNumber() : null,
                tx.getType() != null ? tx.getType().name() : null,
                tx.getAmount(),
                tx.getBalanceAfter(),
                tx.getDescription(),
                tx.getCreatedAt(),
                tx.getCreatedBy() != null ? tx.getCreatedBy().getEmail() : null
        );
    }
}

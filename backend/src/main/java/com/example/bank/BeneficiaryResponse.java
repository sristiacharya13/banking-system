package com.example.bank;

import java.time.LocalDateTime;

public record BeneficiaryResponse(
        Long id,
        Long accountId,
        String accountNumber,
        String name,
        String beneficiaryAccountNumber,
        String bankName,
        String nickname,
        String status,
        LocalDateTime verifiedAt,
        String verifiedBy,
        LocalDateTime waitingPeriodEndsAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        boolean active,
        String ifsc,
        String failureReason
) {
    public BeneficiaryResponse(Beneficiary b) {
        this(
                b.getId(),
                b.getAccount() != null ? b.getAccount().getId() : null,
                b.getAccount() != null ? b.getAccount().getAccountNumber() : null,
                b.getName(),
                b.getAccountNumber(),
                b.getBankName(),
                b.getNickname(),
                b.getStatus() != null ? b.getStatus().name() : null,
                b.getVerifiedAt(),
                b.getVerifiedBy() != null ? b.getVerifiedBy().getEmail() : null,
                b.getWaitingPeriodEndsAt(),
                b.getCreatedAt(),
                b.getUpdatedAt(),
                b.getStatus() == Beneficiary.Status.APPROVED,
                b.getIfsc(),
                b.getFailureReason()
            );
    }
}

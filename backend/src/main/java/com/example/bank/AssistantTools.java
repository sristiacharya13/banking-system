package com.example.bank;

import java.util.Map;
import com.google.adk.tools.Annotations.Schema;

public class AssistantTools {
    private final BeneficiaryService service;
    private final String email;

    public AssistantTools(BeneficiaryService service, String email) {
        this.service = service;
        this.email = email;
    }

    @Schema(description = "Lists the customer's beneficiaries with status and reason")
    public Map<String, Object> myBeneficiaries() {
        var list = service.listMyBeneficiaries(email).stream()
                .map(b -> Map.of("name", b.name(), "status", b.status(), "reason", reason(b)))
                .toList();
        return Map.of("beneficiaries", list);
    }

    private String reason(BeneficiaryResponse b) {
        return switch (b.status()) {
            case "PENDING" -> b.ifsc() == null
                    ? "Edit it and add the IFSC" : "Waiting for you to enter the OTP";
            case "VERIFICATION_FAILED" -> "Verification failed: " + b.failureReason();
            case "VERIFIED" -> "Waiting for manager approval, or automatic approval after "
                    + b.waitingPeriodEndsAt();
            case "REJECTED" -> "Rejected: " + b.failureReason();
            default -> "Approved";
        };
    }
}
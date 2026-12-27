package com.example.bank;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import com.google.adk.tools.Annotations.Schema;

public class AssistantTools {
    private static final DateTimeFormatter WHEN =
            DateTimeFormatter.ofPattern("d MMMM 'at' h:mm a", Locale.ENGLISH);

    private final BeneficiaryService beneficiaries;
    private final TransactionService transactions;
    private final AccountRepository accounts;
    private final AppUser user;
    private final Set<String> answers = new LinkedHashSet<>();

    public AssistantTools(BeneficiaryService beneficiaries, TransactionService transactions,
            AccountRepository accounts, AppUser user) {
        this.beneficiaries = beneficiaries;
        this.transactions = transactions;
        this.accounts = accounts;
        this.user = user;
    }

    public String answer() { return String.join("\n\n", answers); }

    @Schema(description = "Looks up the customer's beneficiaries")
    public Map<String, Object> showBeneficiaries(
            @Schema(name = "filter", description = "PENDING, APPROVED, REJECTED, FAILED or ALL") String filter) {
        String wanted = filter == null ? "ALL" : filter.trim().toUpperCase();
        var text = beneficiaries.listMyBeneficiaries(user.getEmail()).stream()
                .filter(b -> switch (wanted) {
                    case "APPROVED", "REJECTED" -> b.status().equals(wanted);
                    case "FAILED" -> b.status().equals("VERIFICATION_FAILED");
                    case "PENDING" -> !b.status().equals("APPROVED") && !b.status().equals("REJECTED");
                    default -> true;
                })
                .map(this::describe)
                .collect(Collectors.joining("\n"));
        return reply(text.isEmpty() ? "You have no beneficiaries in that group." : text);
    }

    @Schema(description = "Looks up the customer's account balances")
    public Map<String, Object> showBalance() {
        var text = accounts.findByAppUser(user).stream()
                .map(a -> "Your %s account ending %s has a balance of ₹%,.2f (%s).".formatted(
                        a.getType().name().toLowerCase(), last4(a.getAccountNumber()),
                        a.getBalance(), a.getStatus().name().toLowerCase()))
                .collect(Collectors.joining("\n"));
        return reply(text.isEmpty() ? "You don't have any accounts yet." : text);
    }

    @Schema(description = "Looks up the customer's recent transactions")
    public Map<String, Object> showTransactions() {
        var text = transactions.listTransactions(user.getEmail(), null, null, null, null, null, 0, 5)
                .getContent().stream()
                .map(t -> "On %s, a %s of ₹%,.2f on the account ending %s left a balance of ₹%,.2f."
                        .formatted(t.createdAt().format(WHEN), t.type().toLowerCase(), t.amount(),
                                last4(t.accountNumber()), t.balanceAfter()))
                .collect(Collectors.joining("\n"));
        return reply(text.isEmpty() ? "You don't have any transactions yet."
                : "Your latest transactions:\n" + text);
    }

    private String describe(BeneficiaryResponse b) {
        String who = b.name() + " (account ending " + last4(b.beneficiaryAccountNumber()) + ")";
        return switch (b.status()) {
            case "APPROVED" -> who + " is verified and approved for transfers.";
            case "PENDING" -> who + (b.ifsc() == null
                    ? " needs an IFSC. Please edit it to start verification."
                    : " is waiting for you to enter the OTP sent to your email.");
            case "VERIFIED" -> who + " is verified and waiting for the safety period to end"
                    + (b.waitingPeriodEndsAt() == null ? "." : ". It will be approved automatically after "
                            + b.waitingPeriodEndsAt().format(WHEN) + ", unless the bank decides earlier.");
            case "VERIFICATION_FAILED" -> who + " could not be verified. " + fix(b.failureReason());
            case "REJECTED" -> who + " was rejected by the bank. " + (b.failureReason() == null
                    || b.failureReason().isBlank() ? "No reason was recorded."
                    : "Reason given: " + b.failureReason() + ".");
            default -> who + " is being processed.";
        };
    }

    private String fix(String reason) {
        return switch (reason == null ? "" : reason) {
            case "Invalid IFSC" -> "The IFSC isn't recognised. Please check it and edit the beneficiary.";
            case "Account not found" -> "No account was found. Please check the account number and IFSC.";
            case "Name does not match" -> "The name differs from bank records. Please enter it exactly.";
            default -> "Please check the details and edit the beneficiary.";
        };
    }

    private String last4(String number) {
        return number.substring(Math.max(0, number.length() - 4));
    }

    private Map<String, Object> reply(String text) {
        answers.add(text);
        return Map.of("result", text);
    }
}
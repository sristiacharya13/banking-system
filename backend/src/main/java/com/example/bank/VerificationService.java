package com.example.bank;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Service
public class VerificationService {
    public record Result(boolean passed, String message) {}

    private final JdbcClient db;

    public VerificationService(JdbcClient db) { this.db = db; }

    private static final Logger log=LoggerFactory.getLogger(VerificationService.class);

    public Result verify(String ifsc, String accountNumber, String name) {
        if (!ifsc.matches("[A-Z]{4}0[A-Z0-9]{6}")
                || db.sql("SELECT bank_name FROM ifsc_code WHERE ifsc = ?")
                     .param(ifsc).query(String.class).optional().isEmpty()) {
            return new Result(false, "Invalid IFSC");
        }
        // account lookup + simulated penny drop
        var holder = db.sql("SELECT holder_name FROM mock_bank_account "
                        + "WHERE ifsc = ? AND account_number = ?")
                .param(ifsc).param(accountNumber).query(String.class).optional();
        if (holder.isEmpty()) return new Result(false, "Account not found");
        log.info("Simulated penny drop: Rs.1 to account ending {},holder name returned",accountNumber.substring(Math.max(0,accountNumber.length()-4)));
        if (similarity(name, holder.get()) < 0.85) return new Result(false, "Name does not match");
        return new Result(true, "Verified");
    }

    private double similarity(String a, String b) {
        a = a.trim().toLowerCase().replaceAll("\\s+", " ");
        b = b.trim().toLowerCase().replaceAll("\\s+", " ");
        int max = Math.max(a.length(), b.length());
        if (max == 0) return 0;
        int[] row = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) row[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            int diagonal = row[0];
            row[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int above = row[j];
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                row[j] = Math.min(Math.min(row[j] + 1, row[j - 1] + 1), diagonal + cost);
                diagonal = above;
            }
        }
        return 1.0 - (double) row[b.length()] / max;
    }
}
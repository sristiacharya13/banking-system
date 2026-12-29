package com.example.bank;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UpiPinService {
    public enum Check { OK, WRONG, LOCKED, NOT_SET }

    private final JdbcClient db;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    public UpiPinService(JdbcClient db) { this.db = db; }

    public void save(Long userId, String pin) {
        db.sql("REPLACE INTO upi_pin VALUES (?, ?, 0)")
                .param(userId).param(encoder.encode(pin)).update();
    }

    // its own transaction, so a wrong PIN is counted even when the payment is rejected
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Check check(Long userId, String pin) {
        int allowed = db.sql("UPDATE upi_pin SET failed_attempts = failed_attempts + 1 "
                        + "WHERE user_id = ? AND failed_attempts < 3")
                .param(userId).update();
        var hash = db.sql("SELECT pin_hash FROM upi_pin WHERE user_id = ?")
                .param(userId).query(String.class).optional();
        if (hash.isEmpty()) return Check.NOT_SET;
        if (allowed == 0) return Check.LOCKED;
        if (!encoder.matches(pin, hash.get())) return Check.WRONG;
        db.sql("UPDATE upi_pin SET failed_attempts = 0 WHERE user_id = ?").param(userId).update();
        return Check.OK;
    }
}
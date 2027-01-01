package com.example.bank;

import java.time.LocalDateTime;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CardPinService {
    public record PinStatus(boolean set, boolean locked) {}
    public enum Check { OK, WRONG, LOCKED, NOT_SET }

    private final JdbcClient db;
    private final CardRepository cards;
    private final CardOtpService otps;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    public CardPinService(JdbcClient db, CardRepository cards, CardOtpService otps) {
        this.db = db;
        this.cards = cards;
        this.otps = otps;
    }

    @Transactional(readOnly = true)
    public PinStatus status(Long cardId, String email) {
        owned(cardId, email);
        return db.sql("SELECT failed_attempts FROM card_pin WHERE card_id = ?")
                .param(cardId).query(Integer.class).optional()
                .map(failed -> new PinStatus(true, failed >= 3))
                .orElse(new PinStatus(false, false));
    }

    @Transactional
    public void sendOtp(Long cardId, String email) {
        requireActive(owned(cardId, email));
        otps.sendForPin(cardId, email);
    }

    // noRollbackFor keeps the failed OTP attempt count
    @Transactional(noRollbackFor = AccountOperationException.class)
    public void setPin(Long cardId, String otp, String pin, String confirmPin, String email) {
        requireActive(owned(cardId, email));
        if (!pin.equals(confirmPin)) {
            throw new AccountOperationException("The two PINs don't match");
        }
        if (isEasy(pin)) {
            throw new AccountOperationException("Choose a PIN that is harder to guess");
        }
        if (!otps.verify(cardId, otp)) {
            throw new AccountOperationException("Invalid or expired OTP");
        }
        // replacing the row also resets the failed attempts, which unlocks the PIN
        db.sql("REPLACE INTO card_pin VALUES (?, ?, 0, ?)")
                .param(cardId).param(encoder.encode(pin))
                .param(LocalDateTime.now()).update();
    }

    // for the test merchant screen
    public Check check(Long cardId, String pin) {
        int allowed = db.sql("UPDATE card_pin SET failed_attempts = failed_attempts + 1 "
                        + "WHERE card_id = ? AND failed_attempts < 3")
                .param(cardId).update();
        var hash = db.sql("SELECT pin_hash FROM card_pin WHERE card_id = ?")
                .param(cardId).query(String.class).optional();
        if (hash.isEmpty()) return Check.NOT_SET;
        if (allowed == 0) return Check.LOCKED;
        if (!encoder.matches(pin, hash.get())) return Check.WRONG;
        db.sql("UPDATE card_pin SET failed_attempts = 0 WHERE card_id = ?")
                .param(cardId).update();
        return Check.OK;
    }

    private boolean isEasy(String pin) {
        return pin.matches("(\\d)\\1{3}")          // 0000, 1111
                || "0123456789".contains(pin)      // 1234
                || "9876543210".contains(pin);     // 4321
    }

    private Card owned(Long cardId, String email) {
        Card card = cards.findById(cardId)
                .orElseThrow(() -> new AccountNotFoundException("Card not found"));
        AppUser owner = card.getAccount().getAppUser();
        if (owner == null || !owner.getEmail().equalsIgnoreCase(email)) {
            throw new AccountOperationException("Access denied");
        }
        return card;
    }

    private void requireActive(Card card) {
        if (card.getStatus() != Card.Status.ACTIVE) {
            throw new AccountOperationException("PIN can be set only on an active card");
        }
    }
}
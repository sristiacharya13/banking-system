package com.example.bank;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class CardOtpService {
    private final JdbcClient db;
    private final JavaMailSender mail;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
    private final SecureRandom random = new SecureRandom();

    public CardOtpService(JdbcClient db, JavaMailSender mail) {
        this.db = db;
        this.mail = mail;
    }

    public void send(Long cardId, String email) {
        send(cardId, email, "Activate your debit card", "card activation");
    }

    public void sendForPin(Long cardId, String email) {
        send(cardId, email, "Set your card PIN", "card PIN");
    }

    private void send(Long cardId, String email, String subject, String purpose) {
        int recent = db.sql("SELECT COUNT(*) FROM card_otp WHERE card_id = ? AND expires_at > ?")
                .param(cardId).param(LocalDateTime.now().plusMinutes(4))
                .query(Integer.class).single();
        if (recent > 0) {
            throw new AccountOperationException("Wait a minute before requesting another OTP");
        }
        String otp = "%06d".formatted(random.nextInt(1_000_000));
        db.sql("REPLACE INTO card_otp VALUES (?, ?, ?, 0)")
                .param(cardId).param(encoder.encode(otp))
                .param(LocalDateTime.now().plusMinutes(5)).update();

        var message = new SimpleMailMessage();
        message.setTo(email);
        message.setSubject(subject);
        message.setText("Your " + purpose + " OTP is " + otp + ". It expires in 5 minutes.");
        mail.send(message);
    }

    public boolean verify(Long cardId, String otp) {
        int allowed = db.sql("UPDATE card_otp SET attempts = attempts + 1 "
                        + "WHERE card_id = ? AND attempts < 3 AND expires_at > ?")
                .param(cardId).param(LocalDateTime.now()).update();
        if (allowed == 0) return false;
        String hash = db.sql("SELECT otp_hash FROM card_otp WHERE card_id = ?")
                .param(cardId).query(String.class).single();
        if (!encoder.matches(otp, hash)) return false;
        db.sql("DELETE FROM card_otp WHERE card_id = ?").param(cardId).update();
        return true;
    }
}
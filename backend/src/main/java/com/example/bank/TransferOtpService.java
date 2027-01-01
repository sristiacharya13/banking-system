package com.example.bank;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TransferOtpService {
    private final JdbcClient db;
    private final JavaMailSender mail;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
    private final SecureRandom random = new SecureRandom();

    public TransferOtpService(JdbcClient db, JavaMailSender mail) {
        this.db = db;
        this.mail = mail;
    }

    public void send(Long userId, String email, String purpose, String details) {
        int recent = db.sql("SELECT COUNT(*) FROM transfer_otp "
                        + "WHERE user_id = ? AND purpose = ? AND expires_at > ?")
                .param(userId).param(purpose).param(LocalDateTime.now().plusMinutes(4))
                .query(Integer.class).single();
        if (recent > 0) {
            throw new AccountOperationException("Wait a minute before requesting another OTP");
        }
        String otp = "%06d".formatted(random.nextInt(1_000_000));
        db.sql("REPLACE INTO transfer_otp VALUES (?, ?, ?, ?, 0)")
                .param(userId).param(purpose).param(encoder.encode(otp))
                .param(LocalDateTime.now().plusMinutes(5)).update();

        var message = new SimpleMailMessage();
        message.setTo(email);
        message.setSubject("OTP for your transfer");
        message.setText("Your OTP to " + details + " is " + otp + ". It expires in 5 minutes.");
        mail.send(message);
    }

    // its own transaction, so a wrong attempt is counted even if the transfer is rejected
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean verify(Long userId, String purpose, String otp) {
        int allowed = db.sql("UPDATE transfer_otp SET attempts = attempts + 1 "
                        + "WHERE user_id = ? AND purpose = ? AND attempts < 3 AND expires_at > ?")
                .param(userId).param(purpose).param(LocalDateTime.now()).update();
        if (allowed == 0) return false;
        String hash = db.sql("SELECT otp_hash FROM transfer_otp WHERE user_id = ?")
                .param(userId).query(String.class).single();
        if (!encoder.matches(otp, hash)) return false;
        db.sql("DELETE FROM transfer_otp WHERE user_id = ?").param(userId).update();
        return true;
    }
}
package com.example.bank;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class OtpService {
    private final JdbcClient db;
    private final JavaMailSender mail;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
    private final SecureRandom random = new SecureRandom();

    public OtpService(JdbcClient db, JavaMailSender mail) {
        this.db = db;
        this.mail = mail;
    }

    public void send(Long beneficiaryId, String email) {
        String otp = String.format("%06d", random.nextInt(1_000_000));
        db.sql("REPLACE INTO beneficiary_otp VALUES (?, ?, ?, 0)")
                .param(beneficiaryId).param(encoder.encode(otp))
                .param(LocalDateTime.now().plusMinutes(5)).update();

        var message = new SimpleMailMessage();
        message.setTo(email);
        message.setSubject("Your beneficiary OTP");
        message.setText("Your OTP is " + otp + ". It expires in 5 minutes.");
        mail.send(message);
    }

    public boolean verify(Long beneficiaryId, String otp) {
        int allowed = db.sql("UPDATE beneficiary_otp SET attempts = attempts + 1 "
                        + "WHERE beneficiary_id = ? AND attempts < 3 AND expires_at > ?")
                .param(beneficiaryId).param(LocalDateTime.now()).update();
        if (allowed == 0) return false;

        String hash = db.sql("SELECT otp_hash FROM beneficiary_otp WHERE beneficiary_id = ?")
                .param(beneficiaryId).query(String.class).single();
        if (!encoder.matches(otp, hash)) return false;

        db.sql("DELETE FROM beneficiary_otp WHERE beneficiary_id = ?")
                .param(beneficiaryId).update();
        return true;
    }

    public boolean recentlySent(Long beneficiaryId){
        return db.sql("SELECT COUNT(*) from beneficiary_otp WHERE beneficiary_id = ? AND expires_at > ?")
            .param(beneficiaryId).param(LocalDateTime.now().plusMinutes(4))
            .query(Integer.class).single() > 0;
    }

    public void clear(Long beneficiaryId){
        db.sql("DELETE FROM beneficiary_otp WHERE beneficiary_id=?")
            .param(beneficiaryId).update();
    }
}
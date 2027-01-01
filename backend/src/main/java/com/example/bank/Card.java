package com.example.bank;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "card")
public class Card {
    public enum Status { REQUESTED, ISSUED, ACTIVE, FROZEN, BLOCKED, REJECTED }

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id")
    private Account account;

    private String reference;
    private String last4;

    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR)
    private Status status;

    @Column(name = "expiry_date")
    private LocalDate expiryDate;
    private String remarks;
    @Column(name = "updated_by")
    private String updatedBy;
    @Column(name = "created_at")
    private LocalDateTime createdAt;
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
    @Column(name = "atm_limit")
    private BigDecimal atmLimit = new BigDecimal("20000.00");
    @Column(name = "pos_limit")
    private BigDecimal posLimit = new BigDecimal("50000.00");
    @Column(name = "online_limit")
    private BigDecimal onlineLimit = new BigDecimal("25000.00");
    @Version
    private long version;

    protected Card() {}

    public Card(Account account, String by) {
        this.account = account;
        this.reference = UUID.randomUUID().toString();
        // mock card: only the last 4 digits ever exist
        this.last4 = "%04d".formatted(ThreadLocalRandom.current().nextInt(10000));
        this.status = Status.REQUESTED;
        this.updatedBy = by;
        this.createdAt = this.updatedAt = LocalDateTime.now();
    }

    public void move(Status from, Status to, String by) {
        if (status != from) {
            throw new AccountOperationException("Card is " + status + ", expected " + from);
        }
        status = to;
        // updatedBy = by;
        // updatedAt = LocalDateTime.now();
        touch(by);
        if (to == Status.ISSUED) expiryDate = LocalDate.now().plusYears(5);
    }

    public void block(String by) {
        if (status == Status.REQUESTED || status == Status.REJECTED || status == Status.BLOCKED) {
            throw new AccountOperationException("A " + status + " card can't be blocked");
        }
        status = Status.BLOCKED;
        touch(by);
    }

    public void setLimits(BigDecimal atm, BigDecimal pos, BigDecimal online, String by) {
        if (status != Status.ACTIVE) {
            throw new AccountOperationException("Limits can be changed only on an active card");
        }
        atmLimit = atm;
        posLimit = pos;
        onlineLimit = online;
        touch(by);
    }

    private void touch(String by) {
        updatedBy = by;
        updatedAt = LocalDateTime.now();
    }

    public void setRemarks(String remarks) { this.remarks = remarks; }
    public Long getId() { return id; }
    public Account getAccount() { return account; }
    public String getLast4() { return last4; }
    public Status getStatus() { return status; }
    public LocalDate getExpiryDate() { return expiryDate; }
    public String getRemarks() { return remarks; }
    public BigDecimal getAtmLimit() { return atmLimit; }
    public BigDecimal getPosLimit() { return posLimit; }
    public BigDecimal getOnlineLimit() { return onlineLimit; }
}
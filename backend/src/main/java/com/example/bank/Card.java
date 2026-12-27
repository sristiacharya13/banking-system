package com.example.bank;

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
        updatedBy = by;
        updatedAt = LocalDateTime.now();
        if (to == Status.ISSUED) expiryDate = LocalDate.now().plusYears(5);
    }

    public void setRemarks(String remarks) { this.remarks = remarks; }
    public Long getId() { return id; }
    public Account getAccount() { return account; }
    public String getLast4() { return last4; }
    public Status getStatus() { return status; }
    public LocalDate getExpiryDate() { return expiryDate; }
    public String getRemarks() { return remarks; }
}
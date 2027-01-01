package com.example.bank;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NeftService {
    public record Payee(Long id, String name, String accountNumber, String bankName,
                        String fromAccount, BigDecimal balance) {}
    public record Item(String reference, String payeeName, BigDecimal amount, String status,
                       String failureReason, LocalDateTime createdAt) {}
    public record Result(String reference, String status) {}

    private static final String CLEARING = "NEFT_CLEARING";

    private final AccountRepository accounts;
    private final AppUserRepository users;
    private final BeneficiaryRepository beneficiaries;
    private final TransactionRecordRepository records;
    private final TransferOtpService otps;
    private final JdbcClient db;

    public NeftService(AccountRepository accounts, AppUserRepository users,
            BeneficiaryRepository beneficiaries, TransactionRecordRepository records,
            TransferOtpService otps, JdbcClient db) {
        this.accounts = accounts;
        this.users = users;
        this.beneficiaries = beneficiaries;
        this.records = records;
        this.otps = otps;
        this.db = db;
    }

    @Transactional(readOnly = true)
    public List<Payee> payees(String email) {
        return accounts.findByAppUser(user(email)).stream()
                .flatMap(a -> db.sql("SELECT id, name, account_number, bank_name FROM beneficiary "
                                + "WHERE account_id = ? AND status = 'APPROVED'")
                        .param(a.getId())
                        .query((rs, n) -> new Payee(rs.getLong("id"), rs.getString("name"),
                                rs.getString("account_number"), rs.getString("bank_name"),
                                a.getAccountNumber(), a.getBalance()))
                        .list().stream())
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Item> history(String email) {
        return db.sql("SELECT t.reference, n.payee_name, t.amount, t.status, n.failure_reason, "
                        + "t.created_at FROM transfer t JOIN neft_transfer n ON n.reference = t.reference "
                        + "WHERE t.initiated_by = ? ORDER BY t.created_at DESC LIMIT 10")
                .param(user(email).getId())
                .query((rs, n) -> new Item(rs.getString("reference"), rs.getString("payee_name"),
                        rs.getBigDecimal("amount"), rs.getString("status"),
                        rs.getString("failure_reason"),
                        rs.getTimestamp("created_at").toLocalDateTime()))
                .list();
    }

    @Transactional
    public void sendOtp(Long beneficiaryId, BigDecimal amount, String email) {
        AppUser user = user(email);
        Beneficiary payee = approved(beneficiaryId, user);
        if (payee.getAccount().getBalance().compareTo(amount) < 0) {
            throw new InsufficientBalanceException("Insufficient balance for transfer");
        }
        otps.send(user.getId(), email, purpose(beneficiaryId, amount),
                "send ₹" + amount.toPlainString() + " to " + payee.getName());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Result submit(Long beneficiaryId, BigDecimal amount, String note, String key,
            String otp, String email) {
        AppUser user = user(email);
        Beneficiary payee = approved(beneficiaryId, user);
        Account from = accounts.findForUpdate(payee.getAccount().getId())
                .orElseThrow(() -> new AccountNotFoundException("Account not found"));

        var previous = db.sql("SELECT t.reference, t.status, t.amount, n.beneficiary_id "
                        + "FROM transfer t LEFT JOIN neft_transfer n ON n.reference = t.reference "
                        + "WHERE t.initiated_by = ? AND t.idempotency_key = ?")
                .param(user.getId()).param(key)
                .query((rs, n) -> {
                    if (rs.getLong("beneficiary_id") != beneficiaryId
                            || rs.getBigDecimal("amount").compareTo(amount) != 0) {
                        throw new AccountOperationException("This request was already used");
                    }
                    return new Result(rs.getString("reference"), rs.getString("status"));
                })
                .optional();
        if (previous.isPresent()) return previous.get();

        if (from.getStatus() != Account.Status.ACTIVE) {
            throw new AccountOperationException("Your account is not active");
        }
        if (from.getBalance().compareTo(amount) < 0) {
            throw new InsufficientBalanceException("Insufficient balance for transfer");
        }
        if (!otps.verify(user.getId(), purpose(beneficiaryId, amount), otp)) {
            throw new AccountOperationException("Invalid or expired OTP");
        }

        LocalDateTime now = LocalDateTime.now();
        String reference = "NFT" + UUID.randomUUID().toString().replace("-", "")
                .substring(0, 16).toUpperCase();
        from.setBalance(from.getBalance().subtract(amount));
        from.setUpdatedAt(now);

        db.sql("INSERT INTO transfer (reference, type, from_account_id, amount, status, "
                        + "initiated_by, idempotency_key, created_at) "
                        + "VALUES (?, 'NEFT', ?, ?, 'PENDING', ?, ?, ?)")
                .param(reference).param(from.getId()).param(amount)
                .param(user.getId()).param(key).param(now).update();
        db.sql("INSERT INTO neft_transfer (reference, beneficiary_id, payee_name, "
                        + "payee_account, payee_ifsc) VALUES (?, ?, ?, ?, ?)")
                .param(reference).param(beneficiaryId).param(payee.getName())
                .param(payee.getAccountNumber()).param(payee.getIfsc()).update();

        String suffix = note == null || note.isBlank() ? "" : ": " + note.trim();
        record(reference + "-D", from, TransactionRecord.Type.TRANSFER_OUT, amount,
                "NEFT to " + payee.getName() + suffix, user, now);
        ledger(reference, from.getId(), null, "DEBIT", amount, now);
        ledger(reference, null, CLEARING, "CREDIT", amount, now);

        return new Result(reference, "PENDING");
    }

    @Transactional(readOnly = true)
    public List<String> pending() {
        return db.sql("SELECT reference FROM transfer WHERE type = 'NEFT' AND status = 'PENDING' "
                        + "ORDER BY created_at")
                .query(String.class).list();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void settle(String reference) {
        record Row(Long fromId, Long userId, BigDecimal amount, String payeeAccount) {}

        // the row lock stops the same transfer being settled twice
        var found = db.sql("SELECT t.from_account_id, t.initiated_by, t.amount, n.payee_account "
                        + "FROM transfer t JOIN neft_transfer n ON n.reference = t.reference "
                        + "WHERE t.reference = ? AND t.status = 'PENDING' FOR UPDATE")
                .param(reference)
                .query((rs, n) -> new Row(rs.getLong(1), rs.getLong(2),
                        rs.getBigDecimal(3), rs.getString(4)))
                .optional();
        if (found.isEmpty()) return;
        Row row = found.get();
        LocalDateTime now = LocalDateTime.now();

        // does the payee account belong to this bank?
        Account to = db.sql("SELECT id FROM account WHERE account_number = ?")
                .param(row.payeeAccount()).query(Long.class).optional()
                .flatMap(accounts::findForUpdate)
                .orElse(null);

        // simulation rule: an amount ending in .99 is rejected, so you can test refunds
        String failure = null;
        if (row.amount().remainder(BigDecimal.ONE).compareTo(new BigDecimal("0.99")) == 0) {
            failure = "Rejected by the recipient bank (simulated)";
        } else if (to != null && to.getStatus() != Account.Status.ACTIVE) {
            failure = "Recipient account is not active";
        }

        ledger(reference, null, CLEARING, "DEBIT", row.amount(), now);
        if (failure != null) {
            Account from = accounts.findForUpdate(row.fromId()).orElseThrow();
            from.setBalance(from.getBalance().add(row.amount()));
            from.setUpdatedAt(now);
            record(reference + "-R", from, TransactionRecord.Type.TRANSFER_IN, row.amount(),
                    "NEFT refund " + reference, users.findById(row.userId()).orElseThrow(), now);
            ledger(reference, from.getId(), null, "CREDIT", row.amount(), now);
        } else if (to != null) {
            to.setBalance(to.getBalance().add(row.amount()));
            to.setUpdatedAt(now);
            record(reference + "-C", to, TransactionRecord.Type.TRANSFER_IN, row.amount(),
                    "NEFT received " + reference, to.getAppUser(), now);
            ledger(reference, to.getId(), null, "CREDIT", row.amount(), now);
            db.sql("UPDATE transfer SET to_account_id = ? WHERE reference = ?")
                    .param(to.getId()).param(reference).update();
        } else {
            ledger(reference, null, "EXTERNAL_BANK", "CREDIT", row.amount(), now);
        }

        db.sql("UPDATE transfer SET status = ? WHERE reference = ?")
                .param(failure == null ? "COMPLETED" : "FAILED").param(reference).update();
        db.sql("UPDATE neft_transfer SET failure_reason = ?, processed_at = ? WHERE reference = ?")
                .param(failure).param(now).param(reference).update();
    }

    private AppUser user(String email) {
        return users.findByEmailIgnoreCase(email).orElseThrow();
    }

    private Beneficiary approved(Long id, AppUser user) {
        Beneficiary b = beneficiaries.findById(id)
                .orElseThrow(() -> new BeneficiaryNotFoundException("Beneficiary not found"));
        AppUser owner = b.getAccount().getAppUser();
        if (owner == null || !owner.getId().equals(user.getId())) {
            throw new AccountOperationException("Access denied");
        }
        if (b.getStatus() != Beneficiary.Status.APPROVED) {
            throw new AccountOperationException("This beneficiary is not approved yet");
        }
        return b;
    }

    private String purpose(Long beneficiaryId, BigDecimal amount) {
        return "NEFT:" + beneficiaryId + ":" + amount.stripTrailingZeros().toPlainString();
    }

    private void record(String number, Account account, TransactionRecord.Type type,
            BigDecimal amount, String description, AppUser by, LocalDateTime now) {
        TransactionRecord tx = new TransactionRecord();
        tx.setTransactionNumber(number);
        tx.setAccount(account);
        tx.setType(type);
        tx.setAmount(amount);
        tx.setBalanceAfter(account.getBalance());
        tx.setDescription(description);
        tx.setCreatedAt(now);
        tx.setCreatedBy(by);
        records.save(tx);
    }

    private void ledger(String reference, Long accountId, String glCode, String direction,
            BigDecimal amount, LocalDateTime now) {
        db.sql("INSERT INTO ledger_entry (transfer_ref, account_id, gl_code, direction, "
                        + "amount, created_at) VALUES (?, ?, ?, ?, ?, ?)")
                .param(reference).param(accountId).param(glCode).param(direction)
                .param(amount).param(now).update();
    }
}
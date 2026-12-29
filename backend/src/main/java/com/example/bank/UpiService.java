package com.example.bank;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UpiService {
    public record Profile(String vpa, Long accountId, boolean pinSet, boolean pinLocked) {}
    public record Payee(String vpa, String name) {}
    public record Item(String reference, String payeeName, String payeeVpa,
                       BigDecimal amount, String status) {}
    public record Result(String reference, String status) {}
    private record Target(String name, Long accountId) {}

    private static final BigDecimal DAILY_LIMIT = new BigDecimal("100000");

    private final AccountRepository accounts;
    private final AppUserRepository users;
    private final CustomerRepository customers;
    private final TransactionRecordRepository records;
    private final UpiPinService pins;
    private final TransferOtpService otps;
    private final JdbcClient db;

    public UpiService(AccountRepository accounts, AppUserRepository users,
            CustomerRepository customers, TransactionRecordRepository records,
            UpiPinService pins, TransferOtpService otps, JdbcClient db) {
        this.accounts = accounts;
        this.users = users;
        this.customers = customers;
        this.records = records;
        this.pins = pins;
        this.otps = otps;
        this.db = db;
    }

    @Transactional(readOnly = true)
    public Profile profile(String email) {
        Long userId = user(email).getId();
        var failed = db.sql("SELECT failed_attempts FROM upi_pin WHERE user_id = ?")
                .param(userId).query(Integer.class).optional();
        return db.sql("SELECT vpa, account_id FROM upi_id WHERE user_id = ?")
                .param(userId)
                .query((rs, n) -> new Profile(rs.getString("vpa"), rs.getLong("account_id"),
                        failed.isPresent(), failed.orElse(0) >= 3))
                .optional()
                .orElse(new Profile(null, null, false, false));
    }

    // creates the UPI ID, or changes the linked account if one already exists
    @Transactional
    public void link(String handle, Long accountId, String email) {
        AppUser user = user(email);
        Account account = accounts.findById(accountId)
                .orElseThrow(() -> new AccountNotFoundException("Account not found"));
        if (account.getAppUser() == null || !account.getAppUser().getId().equals(user.getId())) {
            throw new AccountOperationException("Access denied");
        }
        if (account.getStatus() != Account.Status.ACTIVE) {
            throw new AccountOperationException("Account is not active");
        }
        int updated = db.sql("UPDATE upi_id SET account_id = ? WHERE user_id = ?")
                .param(accountId).param(user.getId()).update();
        if (updated > 0) return;

        String vpa = handle.toLowerCase(Locale.ROOT) + "@credora";
        int taken = db.sql("SELECT COUNT(*) FROM upi_id WHERE vpa = ?")
                .param(vpa).query(Integer.class).single();
        if (taken > 0) throw new AccountOperationException("That UPI ID is taken");
        db.sql("INSERT INTO upi_id VALUES (?, ?, ?)")
                .param(vpa).param(user.getId()).param(accountId).update();
    }

    @Transactional
    public void sendPinOtp(String email) {
        AppUser user = user(email);
        requireVpa(user);
        otps.send(user.getId(), email, "UPI_PIN", "set your UPI PIN");
    }

    @Transactional
    public void setPin(String otp, String pin, String confirmPin, String email) {
        AppUser user = user(email);
        requireVpa(user);
        if (!pin.equals(confirmPin)) {
            throw new AccountOperationException("The two PINs don't match");
        }
        if (pin.matches("(\\d)\\1{5}") || "0123456789".contains(pin) || "9876543210".contains(pin)) {
            throw new AccountOperationException("Choose a PIN that is harder to guess");
        }
        if (!otps.verify(user.getId(), "UPI_PIN", otp)) {
            throw new AccountOperationException("Invalid or expired OTP");
        }
        pins.save(user.getId(), pin);
    }

    @Transactional(readOnly = true)
    public Payee lookup(String vpa) {
        String id = vpa.trim().toLowerCase(Locale.ROOT);
        return new Payee(id, resolve(id).name());
    }

    @Transactional(readOnly = true)
    public List<Item> history(String email) {
        return db.sql("SELECT t.reference, u.payee_name, u.payee_vpa, t.amount, t.status "
                        + "FROM transfer t JOIN upi_transfer u ON u.reference = t.reference "
                        + "WHERE t.initiated_by = ? ORDER BY t.created_at DESC LIMIT 10")
                .param(user(email).getId())
                .query((rs, n) -> new Item(rs.getString("reference"), rs.getString("payee_name"),
                        rs.getString("payee_vpa"), rs.getBigDecimal("amount"),
                        rs.getString("status")))
                .list();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Result pay(String vpa, BigDecimal amount, String note, String pin,
            String key, String email) {
        AppUser user = user(email);
        String payeeVpa = vpa.trim().toLowerCase(Locale.ROOT);

        // locking this row makes one user's UPI payments run one at a time
        var link = db.sql("SELECT vpa, account_id FROM upi_id WHERE user_id = ? FOR UPDATE")
                .param(user.getId())
                .query((rs, n) -> new Target(rs.getString("vpa"), rs.getLong("account_id")))
                .optional()
                .orElseThrow(() -> new AccountOperationException("Create your UPI ID first"));
        String myVpa = link.name();
        Long fromId = link.accountId();

        var previous = db.sql("SELECT t.reference, t.status, t.amount, u.payee_vpa "
                        + "FROM transfer t LEFT JOIN upi_transfer u ON u.reference = t.reference "
                        + "WHERE t.initiated_by = ? AND t.idempotency_key = ?")
                .param(user.getId()).param(key)
                .query((rs, n) -> {
                    if (!payeeVpa.equals(rs.getString("payee_vpa"))
                            || rs.getBigDecimal("amount").compareTo(amount) != 0) {
                        throw new AccountOperationException("This request was already used");
                    }
                    return new Result(rs.getString("reference"), rs.getString("status"));
                })
                .optional();
        if (previous.isPresent()) return previous.get();

        Target target = resolve(payeeVpa);
        Long toId = target.accountId();
        if (fromId.equals(toId)) {
            throw new AccountOperationException("You can't pay your own UPI ID");
        }

        // lock in id order, the same as the other transfers
        if (toId != null && toId < fromId) lock(toId);
        Account from = lock(fromId);
        Account to = toId == null ? null : lock(toId);

        if (from.getStatus() != Account.Status.ACTIVE) {
            throw new AccountOperationException("Your account is not active");
        }
        if (to != null && to.getStatus() != Account.Status.ACTIVE) {
            throw new AccountOperationException("The recipient can't receive money right now");
        }
        if (from.getBalance().compareTo(amount) < 0) {
            throw new InsufficientBalanceException("Insufficient balance for payment");
        }
        BigDecimal today = db.sql("SELECT COALESCE(SUM(amount), 0) FROM transfer "
                        + "WHERE initiated_by = ? AND type = 'UPI' AND created_at >= ?")
                .param(user.getId()).param(LocalDate.now().atStartOfDay())
                .query(BigDecimal.class).single();
        if (today.add(amount).compareTo(DAILY_LIMIT) > 0) {
            throw new AccountOperationException("This would cross the daily UPI limit of ₹1,00,000");
        }

        switch (pins.check(user.getId(), pin)) {
            case NOT_SET -> throw new AccountOperationException("Set your UPI PIN first");
            case LOCKED -> throw new AccountOperationException("UPI PIN locked. Reset it to continue");
            case WRONG -> throw new AccountOperationException("Wrong UPI PIN");
            case OK -> { }
        }

        LocalDateTime now = LocalDateTime.now();
        String reference = "UPI" + UUID.randomUUID().toString().replace("-", "")
                .substring(0, 16).toUpperCase();
        String suffix = note == null || note.isBlank() ? "" : ": " + note.trim();

        from.setBalance(from.getBalance().subtract(amount));
        from.setUpdatedAt(now);
        db.sql("INSERT INTO transfer (reference, type, from_account_id, to_account_id, amount, "
                        + "status, initiated_by, idempotency_key, created_at) "
                        + "VALUES (?, 'UPI', ?, ?, ?, 'COMPLETED', ?, ?, ?)")
                .param(reference).param(fromId).param(toId).param(amount)
                .param(user.getId()).param(key).param(now).update();
        db.sql("INSERT INTO upi_transfer VALUES (?, ?, ?)")
                .param(reference).param(payeeVpa).param(target.name()).update();
        record(reference + "-D", from, TransactionRecord.Type.TRANSFER_OUT, amount,
                "UPI to " + payeeVpa + suffix, user, now);
        ledger(reference, fromId, null, "DEBIT", amount, now);

        if (to != null) {
            to.setBalance(to.getBalance().add(amount));
            to.setUpdatedAt(now);
            record(reference + "-C", to, TransactionRecord.Type.TRANSFER_IN, amount,
                    "UPI from " + myVpa + suffix, to.getAppUser(), now);
            ledger(reference, toId, null, "CREDIT", amount, now);
        } else {
            ledger(reference, null, "EXTERNAL_BANK", "CREDIT", amount, now);
        }
        return new Result(reference, "COMPLETED");
    }

    private Target resolve(String vpa) {
        var internal = db.sql("SELECT user_id, account_id FROM upi_id WHERE vpa = ?")
                .param(vpa)
                .query((rs, n) -> {
                    AppUser owner = users.findById(rs.getLong("user_id")).orElseThrow();
                    String name = customers.findByAppUser(owner)
                            .map(c -> c.getFullName()).orElse(vpa);
                    return new Target(name, rs.getLong("account_id"));
                })
                .optional();
        if (internal.isPresent()) return internal.get();

        return db.sql("SELECT name FROM upi_demo WHERE vpa = ?")
                .param(vpa).query(String.class).optional()
                .map(name -> new Target(name, null))
                .orElseThrow(() -> new AccountOperationException("No such UPI ID"));
    }

    private AppUser user(String email) {
        return users.findByEmailIgnoreCase(email).orElseThrow();
    }

    private void requireVpa(AppUser user) {
        int count = db.sql("SELECT COUNT(*) FROM upi_id WHERE user_id = ?")
                .param(user.getId()).query(Integer.class).single();
        if (count == 0) throw new AccountOperationException("Create your UPI ID first");
    }

    private Account lock(Long id) {
        return accounts.findForUpdate(id)
                .orElseThrow(() -> new AccountNotFoundException("Account not found"));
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
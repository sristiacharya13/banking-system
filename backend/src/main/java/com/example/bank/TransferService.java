package com.example.bank;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TransferService {
    public record Result(String reference, BigDecimal amount, String status) {}

    private final AccountRepository accounts;
    private final AppUserRepository users;
    private final TransactionRecordRepository records;
    private final JdbcClient db;

    public TransferService(AccountRepository accounts, AppUserRepository users,
            TransactionRecordRepository records, JdbcClient db) {
        this.accounts = accounts;
        this.users = users;
        this.records = records;
        this.db = db;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Result self(Long fromId, Long toId, BigDecimal amount, String note,
            String key, String email) {
        if (fromId.equals(toId)) {
            throw new AccountOperationException("Choose two different accounts");
        }
        AppUser user = users.findByEmailIgnoreCase(email).orElseThrow();

        // always lock the lower id first, so two opposite transfers can't deadlock
        Account first = lock(Math.min(fromId, toId), user);
        Account second = lock(Math.max(fromId, toId), user);
        Account from = first.getId().equals(fromId) ? first : second;
        Account to = from == first ? second : first;

        // checked after locking, so a simultaneous retry waits and then sees it
        var previous = db.sql("SELECT reference, amount, status, from_account_id, to_account_id "
                        + "FROM transfer WHERE initiated_by = ? AND idempotency_key = ?")
                .param(user.getId()).param(key)
                .query((rs, n) -> {
                    if (rs.getLong("from_account_id") != fromId
                            || rs.getLong("to_account_id") != toId
                            || rs.getBigDecimal("amount").compareTo(amount) != 0) {
                        throw new AccountOperationException("This request was already used");
                    }
                    return new Result(rs.getString("reference"),
                            rs.getBigDecimal("amount"), rs.getString("status"));
                })
                .optional();
        if (previous.isPresent()) return previous.get();

        if (from.getStatus() != Account.Status.ACTIVE || to.getStatus() != Account.Status.ACTIVE) {
            throw new AccountOperationException("Both accounts must be active");
        }
        if (from.getBalance().compareTo(amount) < 0) {
            throw new InsufficientBalanceException("Insufficient balance for transfer");
        }

        LocalDateTime now = LocalDateTime.now();
        from.setBalance(from.getBalance().subtract(amount));
        from.setUpdatedAt(now);
        to.setBalance(to.getBalance().add(amount));
        to.setUpdatedAt(now);

        String reference = "TRF" + UUID.randomUUID().toString().replace("-", "")
                .substring(0, 16).toUpperCase();
        db.sql("INSERT INTO transfer VALUES (?, 'SELF', ?, ?, ?, 'COMPLETED', ?, ?, ?)")
                .param(reference).param(fromId).param(toId).param(amount)
                .param(user.getId()).param(key).param(now).update();

        String suffix = note == null || note.isBlank() ? "" : ": " + note.trim();
        record(reference + "-D", from, TransactionRecord.Type.TRANSFER_OUT, amount,
                "Transfer to " + to.getAccountNumber() + suffix, user, now);
        record(reference + "-C", to, TransactionRecord.Type.TRANSFER_IN, amount,
                "Transfer from " + from.getAccountNumber() + suffix, user, now);
        ledger(reference, fromId, "DEBIT", amount, now);
        ledger(reference, toId, "CREDIT", amount, now);

        return new Result(reference, amount, "COMPLETED");
    }

    private Account lock(Long id, AppUser user) {
        Account account = accounts.findForUpdate(id)
                .orElseThrow(() -> new AccountNotFoundException("Account not found"));
        if (account.getAppUser() == null || !account.getAppUser().getId().equals(user.getId())) {
            throw new AccountOperationException("Access denied");
        }
        return account;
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

    private void ledger(String reference, Long accountId, String direction,
            BigDecimal amount, LocalDateTime now) {
        db.sql("INSERT INTO ledger_entry (transfer_ref, account_id, direction, amount, created_at) "
                        + "VALUES (?, ?, ?, ?, ?)")
                .param(reference).param(accountId).param(direction)
                .param(amount).param(now).update();
    }
}
package com.example.bank;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class CardService {
    public record View(Long id, String maskedNumber, String accountNumber, Card.Status status,
                       LocalDate expiryDate, String remarks, BigDecimal atmLimit,
                       BigDecimal posLimit, BigDecimal onlineLimit) {}

    private final CardRepository cards;
    private final AccountRepository accounts;
    private final AppUserRepository users;
    private final CardOtpService otps;

    public CardService(CardRepository cards, AccountRepository accounts,
            AppUserRepository users, CardOtpService otps) {
        this.cards = cards;
        this.accounts = accounts;
        this.users = users;
        this.otps = otps;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public View request(Long accountId, String email) {
        return view(create(accountId, email));
    }

    @Transactional(readOnly = true)
    public List<View> mine(String email) {
        return cards.findByAccountAppUserOrderByCreatedAtDesc(user(email))
                .stream().map(this::view).toList();
    }

    @Transactional(readOnly = true)
    public List<View> all() {
        return cards.findAllByOrderByCreatedAtDesc().stream().map(this::view).toList();
    }

    public View approve(Long id, String manager) {
        Card card = find(id);
        card.move(Card.Status.REQUESTED, Card.Status.ISSUED, manager);
        return view(card);
    }

    public View reject(Long id, String reason, String manager) {
        Card card = find(id);
        card.move(Card.Status.REQUESTED, Card.Status.REJECTED, manager);
        card.setRemarks(reason);
        return view(card);
    }

    public void sendActivationOtp(Long id, String email) {
        Card card = owned(id, email);
        if (card.getStatus() != Card.Status.ISSUED) {
            throw new AccountOperationException("This card is not awaiting activation");
        }
        otps.send(id, email);
    }

    // noRollbackFor keeps the failed-attempt count
    @Transactional(noRollbackFor = AccountOperationException.class)
    public View activate(Long id, String otp, String email) {
        Card card = owned(id, email);
        if (card.getStatus() != Card.Status.ISSUED) {
            throw new AccountOperationException("This card is not awaiting activation");
        }
        if (!otps.verify(id, otp)) {
            throw new AccountOperationException("Invalid or expired OTP");
        }
        card.move(Card.Status.ISSUED, Card.Status.ACTIVE, email);
        return view(card);
    }

    public View freeze(Long id, String email) {
        Card card = owned(id, email);
        card.move(Card.Status.ACTIVE, Card.Status.FROZEN, email);
        return view(card);
    }

    public View unfreeze(Long id, String email) {
        Card card = owned(id, email);
        card.move(Card.Status.FROZEN, Card.Status.ACTIVE, email);
        return view(card);
    }

    public View block(Long id, String email) {
        Card card = owned(id, email);
        card.block(email);
        return view(card);
    }

    // blocks the old card (if not already) and requests a new one
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public View replace(Long id, String email) {
        Card old = owned(id, email);
        if (old.getStatus() != Card.Status.BLOCKED) {
            old.block(email);
            cards.flush(); // free the one-card-per-account slot first
        }
        return view(create(old.getAccount().getId(), email));
    }

    public View limits(Long id, BigDecimal atm, BigDecimal pos, BigDecimal online, String email) {
        Card card = owned(id, email);
        card.setLimits(atm, pos, online, email);
        return view(card);
    }

    private Card create(Long accountId, String email) {
        Account account = accounts.findForUpdate(accountId)
                .orElseThrow(() -> new AccountNotFoundException("Account not found"));
        requireOwner(account, email);
        if (account.getStatus() != Account.Status.ACTIVE) {
            throw new AccountOperationException("Account is not active");
        }
        if (cards.existsByAccountAndStatusNotIn(account,
                List.of(Card.Status.REJECTED, Card.Status.BLOCKED))) {
            throw new AccountOperationException("This account already has a card or request");
        }
        return cards.save(new Card(account, email));
    }

    private Card find(Long id) {
        return cards.findById(id)
                .orElseThrow(() -> new AccountNotFoundException("Card not found"));
    }

    private Card owned(Long id, String email) {
        Card card = find(id);
        requireOwner(card.getAccount(), email);
        return card;
    }

    private AppUser user(String email) {
        return users.findByEmailIgnoreCase(email).orElseThrow();
    }

    private void requireOwner(Account account, String email) {
        if (account.getAppUser() == null
                || !account.getAppUser().getId().equals(user(email).getId())) {
            throw new AccountOperationException("Access denied");
        }
    }

    private View view(Card c) {
        return new View(c.getId(), "XXXX XXXX XXXX " + c.getLast4(),
                c.getAccount().getAccountNumber(), c.getStatus(), c.getExpiryDate(),
                c.getRemarks(), c.getAtmLimit(), c.getPosLimit(), c.getOnlineLimit());
    }
}
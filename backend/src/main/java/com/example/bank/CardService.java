package com.example.bank;

import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class CardService {
    public record View(Long id, String maskedNumber, String accountNumber,
                       Card.Status status, LocalDate expiryDate, String remarks) {}

    private final CardRepository cards;
    private final AccountRepository accounts;
    private final AppUserRepository users;

    public CardService(CardRepository cards, AccountRepository accounts, AppUserRepository users) {
        this.cards = cards;
        this.accounts = accounts;
        this.users = users;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public View request(Long accountId, String email) {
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
        return view(cards.save(new Card(account, email)));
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

    public View activate(Long id, String email) {
        Card card = find(id);
        requireOwner(card.getAccount(), email);
        card.move(Card.Status.ISSUED, Card.Status.ACTIVE, email);
        return view(card);
    }

    private Card find(Long id) {
        return cards.findById(id)
                .orElseThrow(() -> new AccountNotFoundException("Card not found"));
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
                c.getAccount().getAccountNumber(), c.getStatus(),
                c.getExpiryDate(), c.getRemarks());
    }
}
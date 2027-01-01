package com.example.bank;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import com.google.adk.tools.Annotations.Schema;

public class CardAssistantTools {
    // a button the customer has to click; nothing runs without it
    public record Action(String label, String method, String url,
                         Map<String, Object> body, String warning) {}

    private static final DateTimeFormatter MONTH =
            DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH);

    private final CardService cards;
    private final AccountRepository accounts;
    private final AppUser user;
    private final Set<String> digits;
    private final Set<String> answers = new LinkedHashSet<>();
    private final Map<String, Action> actions = new LinkedHashMap<>();

    public CardAssistantTools(CardService cards, AccountRepository accounts,
            AppUser user, String question) {
        this.cards = cards;
        this.accounts = accounts;
        this.user = user;
        this.digits = Pattern.compile("\\b\\d{4}\\b").matcher(question).results()
                .map(m -> m.group()).collect(Collectors.toSet());
    }

    public String answer() { return String.join("\n\n", answers); }

    public List<Action> actions() { return new ArrayList<>(actions.values()); }

    @Schema(description = "Shows the customer's debit cards, their status and limits")
    public Map<String, Object> showCards() {
        var text = cards.mine(user.getEmail()).stream()
                .filter(c -> matches(c.maskedNumber()))
                .map(this::describe)
                .collect(Collectors.joining("\n"));
        return reply(text.isEmpty() ? "I couldn't find a matching debit card." : text);
    }

    @Schema(description = "Prepares a card action for the customer to confirm")
    public Map<String, Object> prepareCardAction(
            @Schema(name = "action", description = "REQUEST, FREEZE, UNFREEZE, BLOCK or REPLACE")
            String action) {
        String wanted = action == null ? "" : action.trim().toUpperCase(Locale.ROOT);
        return switch (wanted) {
            case "REQUEST" -> prepareRequest();
            case "FREEZE", "UNFREEZE", "BLOCK", "REPLACE" -> prepareChange(wanted);
            default -> reply("I can request, freeze, unfreeze, block or replace a card.");
        };
    }

    private Map<String, Object> prepareRequest() {
        var mine = cards.mine(user.getEmail());
        var eligible = accounts.findByAppUser(user).stream()
                .filter(a -> a.getStatus() == Account.Status.ACTIVE)
                .filter(a -> mine.stream().noneMatch(c ->
                        c.accountNumber().equals(a.getAccountNumber()) && isOpen(c)))
                .filter(a -> matches(a.getAccountNumber()))
                .toList();
        if (eligible.isEmpty()) {
            return reply("You have no active account without a card or pending request.");
        }
        for (var a : eligible) {
            String label = "Request card for account ending " + last4(a.getAccountNumber());
            actions.put(label, new Action(label, "POST", "/api/cards",
                    Map.of("accountId", a.getId()), null));
        }
        return reply("Please confirm your card request below.");
    }

    private Map<String, Object> prepareChange(String action) {
        var mine = cards.mine(user.getEmail());
        var found = mine.stream()
                .filter(c -> matches(c.maskedNumber()))
                .filter(c -> switch (action) {
                    case "FREEZE" -> c.status() == Card.Status.ACTIVE;
                    case "UNFREEZE" -> c.status() == Card.Status.FROZEN;
                    default -> isLive(c);
                })
                .toList();

        // an already blocked card can still be replaced if its account has no other card
        if (found.isEmpty() && action.equals("REPLACE")) {
            found = mine.stream()
                    .filter(c -> matches(c.maskedNumber()))
                    .filter(c -> c.status() == Card.Status.BLOCKED)
                    .filter(c -> mine.stream().noneMatch(o ->
                            o.accountNumber().equals(c.accountNumber()) && isOpen(o)))
                    .limit(1)
                    .toList();
        }
        if (found.isEmpty()) {
            return reply("You have no matching card that you can "
                    + action.toLowerCase(Locale.ROOT) + " right now.");
        }

        String method = action.equals("REPLACE") ? "POST" : "PUT";
        String warning = switch (action) {
            case "BLOCK" -> "Blocking is permanent. Continue?";
            case "REPLACE" -> "Your old card will be blocked permanently. Continue?";
            default -> null;
        };
        String verb = action.charAt(0) + action.substring(1).toLowerCase(Locale.ROOT);
        for (var c : found) {
            String label = verb + " card ending " + last4(c.maskedNumber());
            String url = "/api/cards/" + c.id() + "/" + action.toLowerCase(Locale.ROOT);
            actions.put(url, new Action(label, method, url, null, warning));
        }
        return reply("Nothing has changed yet. Please confirm below."
                + (warning == null ? "" : " This can't be undone."));
    }

    private String describe(CardService.View c) {
        String who = "Your card ending " + last4(c.maskedNumber())
                + " (account ending " + last4(c.accountNumber()) + ")";
        String limits = " Daily limits: ATM ₹%,.0f, shop ₹%,.0f, online ₹%,.0f."
                .formatted(c.atmLimit(), c.posLimit(), c.onlineLimit());
        return switch (c.status()) {
            case REQUESTED -> who + " is waiting for the bank's approval.";
            case ISSUED -> who + " has been issued. Activate it on the Cards page.";
            case ACTIVE -> who + " is active until " + c.expiryDate().format(MONTH) + "." + limits;
            case FROZEN -> who + " is frozen. You can unfreeze it at any time." + limits;
            case BLOCKED -> who + " is permanently blocked.";
            case REJECTED -> who + " was not approved." + (c.remarks() == null
                    || c.remarks().isBlank() ? "" : " Reason: " + c.remarks() + ".");
        };
    }

    private boolean isLive(CardService.View c) {
        return c.status() == Card.Status.ISSUED || c.status() == Card.Status.ACTIVE
                || c.status() == Card.Status.FROZEN;
    }

    private boolean isOpen(CardService.View c) {
        return c.status() != Card.Status.BLOCKED && c.status() != Card.Status.REJECTED;
    }

    private boolean matches(String number) {
        return digits.isEmpty() || digits.contains(last4(number));
    }

    private String last4(String number) {
        return number.substring(Math.max(0, number.length() - 4));
    }

    private Map<String, Object> reply(String text) {
        answers.add(text);
        return Map.of("result", text);
    }
}
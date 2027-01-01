package com.example.bank;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.Locale;
import java.util.regex.Pattern;

import com.google.adk.agents.LlmAgent;
import com.google.adk.models.langchain4j.LangChain4j;
import com.google.adk.runner.InMemoryRunner;
import com.google.adk.tools.FunctionTool;
import com.google.genai.types.Content;
import com.google.genai.types.Part;
import dev.langchain4j.model.ollama.OllamaChatModel;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
public class AssistantController {

    record Question(@NotBlank @Size(max = 300) String question) {}
    record Answer(String answer, List<CardAssistantTools.Action> actions) {}

    private final BeneficiaryService service;
    private final TransactionService transactions;
    private final CardService cards;
    private final AccountRepository accounts;
    private final AppUserRepository users;
    private final CustomerRepository customers;
    private final String modelName;

        // clear commands are decided in Java; the small model often misses them
    private String cardAction(String question) {
        String q = question.toLowerCase(Locale.ROOT);
        if (!has(q, "cards?")) return null;
        if (has(q, "unblock")) return "UNBLOCK";
        if (has(q, "unfreeze")) return "UNFREEZE";
        if (has(q, "replace|replacement")) return "REPLACE";
        if (has(q, "freeze")) return "FREEZE";
        if (has(q, "block|close|cancel|lost|stolen")) return "BLOCK";
        if (has(q, "request|apply|order")
                || (has(q, "need|want|get") && has(q, "new"))) return "REQUEST";
        return null;
    }

    private boolean has(String text, String words) {
        return Pattern.compile("\\b(" + words + ")\\b").matcher(text).find();
    }

    public AssistantController(BeneficiaryService service, TransactionService transactions,
            CardService cards, AccountRepository accounts, AppUserRepository users,
            CustomerRepository customers,
            @Value("${ai.model:qwen3:1.7b}") String modelName) {
        this.service = service;
        this.transactions = transactions;
        this.cards = cards;
        this.accounts = accounts;
        this.users = users;
        this.customers = customers;
        this.modelName = modelName;
    }

    @PostMapping("/api/assistant")
    @PreAuthorize("hasRole('CUSTOMER')")
    public Answer ask(@Valid @RequestBody Question body, Authentication auth) {
        String question = body.question();

        // secrets never reach the model
        if (question.matches("(?is).*\\b(pin|cvv)\\b.*")) {
            return text("Please don't type PINs or card details here. "
                    + "You can set or change your PIN on the Cards page.");
        }
        // card actions are allowed because they only prepare a button
        if (!question.toLowerCase().contains("card") && question.matches(
                "(?is)^\\s*(please\\s+)?(approve|reject|delete|add|send|transfer)\\b.*")) {
            return text("I can only show information. I can't change that.");
        }

        try {
            var user = users.findByEmailIgnoreCase(auth.getName()).orElseThrow();
            String name = customers.findByAppUser(user)
                    .map(c -> c.getFullName().trim().split("\\s+")[0])
                    .orElse("there");

            // tools are tied to the logged-in customer
            var tools = new AssistantTools(service, transactions, accounts, user);
            var cardTools = new CardAssistantTools(cards, accounts, user, question);

            String action = cardAction(question);
            if ("UNBLOCK".equals(action)) {
                return text("A blocked card can't be unblocked. Ask me to replace it instead.");
            }
            if (action != null) {
                cardTools.prepareCardAction(action);
                return new Answer("Hi " + name + ",\n\n" + cardTools.answer(), cardTools.actions());
            }

            var model = OllamaChatModel.builder()
                    .baseUrl("http://localhost:11434")
                    .modelName(modelName)
                    .temperature(0.0)
                    .timeout(Duration.ofMinutes(3))
                    .build();

            var agent = LlmAgent.builder()
                    .name("banking_assistant")
                    .description("Looks up banking information and prepares card actions")
                    .model(LangChain4j.builder().chatModel(model).modelName(modelName).build())
                    .instruction("""
                            Call the matching tool once.
                            Beneficiaries: showBeneficiaries with PENDING, APPROVED,
                            REJECTED, FAILED or ALL.
                            Balance: showBalance. Transactions: showTransactions.
                            Questions about cards, card status or limits: showCards.
                            To get a new card: prepareCardAction with REQUEST.
                            To freeze: FREEZE. To unfreeze: UNFREEZE.
                            To block or close a card: BLOCK.
                            To replace a lost or damaged card: REPLACE.
                            For anything else, call no tool.
                            """)
                    .tools(FunctionTool.create(tools, "showBeneficiaries"),
                           FunctionTool.create(tools, "showBalance"),
                           FunctionTool.create(tools, "showTransactions"),
                           FunctionTool.create(cardTools, "showCards"),
                           FunctionTool.create(cardTools, "prepareCardAction"))
                    .build();

            var runner = new InMemoryRunner(agent);
            var session = runner.sessionService()
                    .createSession(runner.appName(), auth.getName())
                    .blockingGet();

            // the model only picks the tool; its own wording is ignored
            runner.runAsync(auth.getName(), session.id(),
                            Content.fromParts(Part.fromText(question)))
                    .blockingForEach(event -> {});

            String result = Stream.of(tools.answer(), cardTools.answer())
                    .filter(s -> !s.isEmpty())
                    .collect(Collectors.joining("\n\n"));
            if (result.isEmpty()) {
                result = "I can help with your cards, beneficiaries, balances and transactions.";
            }

            return new Answer("Hi " + name + ",\n\n" + result, cardTools.actions());
        } catch (Exception e) {
            LoggerFactory.getLogger(getClass()).error("Assistant failed", e);
            return text("The assistant is unavailable right now.");
        }
    }

    private Answer text(String message) {
        return new Answer(message, List.of());
    }
}
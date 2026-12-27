package com.example.bank;

import java.time.Duration;
import java.util.Map;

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

    private final BeneficiaryService service;
    private final TransactionService transactions;
    private final AccountRepository accounts;
    private final AppUserRepository users;
    private final CustomerRepository customers;
    private final String modelName;

    public AssistantController(BeneficiaryService service, TransactionService transactions,
            AccountRepository accounts, AppUserRepository users, CustomerRepository customers,
            @Value("${ai.model:qwen3:1.7b}") String modelName) {
        this.service = service;
        this.transactions = transactions;
        this.accounts = accounts;
        this.users = users;
        this.customers = customers;
        this.modelName = modelName;
    }

    @PostMapping("/api/assistant")
    @PreAuthorize("hasRole('CUSTOMER')")
    public Map<String, String> ask(@Valid @RequestBody Question body, Authentication auth) {
        // basic safeguard: the assistant is read-only
        if (body.question().matches(
                "(?is)^\\s*(please\\s+)?(approve|reject|delete|add|send|transfer)\\b.*")) {
            return Map.of("answer", "I can only show information. I can't change anything.");
        }

        try {
            var user = users.findByEmailIgnoreCase(auth.getName()).orElseThrow();
            String name = customers.findByAppUser(user)
                    .map(c -> c.getFullName().trim().split("\\s+")[0])
                    .orElse("there");

            // tools are tied to the logged-in customer
            var tools = new AssistantTools(service, transactions, accounts, user);

            var model = OllamaChatModel.builder()
                    .baseUrl("http://localhost:11434")
                    .modelName(modelName)
                    .temperature(0.0)
                    .timeout(Duration.ofMinutes(3))
                    .build();

            var agent = LlmAgent.builder()
                    .name("banking_assistant")
                    .description("Looks up beneficiaries, balances and transactions")
                    .model(LangChain4j.builder().chatModel(model).modelName(modelName).build())
                    .instruction("""
                            Call the matching tool once.
                            Beneficiaries: showBeneficiaries with PENDING, APPROVED,
                            REJECTED, FAILED or ALL.
                            Balance: showBalance. Transactions: showTransactions.
                            For anything else, call no tool.
                            """)
                    .tools(FunctionTool.create(tools, "showBeneficiaries"),
                           FunctionTool.create(tools, "showBalance"),
                           FunctionTool.create(tools, "showTransactions"))
                    .build();

            var runner = new InMemoryRunner(agent);
            var session = runner.sessionService()
                    .createSession(runner.appName(), auth.getName())
                    .blockingGet();

            // the model only picks the tool; its own wording is ignored
            runner.runAsync(auth.getName(), session.id(),
                            Content.fromParts(Part.fromText(body.question())))
                    .blockingForEach(event -> {});

            String result = tools.answer().isEmpty()
                    ? "I can help with your beneficiaries, balances and recent transactions."
                    : tools.answer();

            return Map.of("answer", "Hi " + name + ",\n\n" + result);
        } catch (Exception e) {
            LoggerFactory.getLogger(getClass()).error("Assistant failed", e);
            return Map.of("answer", "The assistant is unavailable right now.");
        }
    }
}
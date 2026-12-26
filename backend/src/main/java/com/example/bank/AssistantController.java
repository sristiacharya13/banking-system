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
    private final String modelName;

    public AssistantController(BeneficiaryService service,
            @Value("${ai.model:qwen3:1.7b}") String modelName) {
        this.service = service;
        this.modelName = modelName;
    }

    @PostMapping("/api/assistant")
    @PreAuthorize("hasRole('CUSTOMER')")
    public Map<String, String> ask(@Valid @RequestBody Question body, Authentication auth) {
        try {
            var model = OllamaChatModel.builder()
                    .baseUrl("http://localhost:11434")
                    .modelName(modelName)
                    .temperature(0.0)
                    .timeout(Duration.ofMinutes(3))
                    .build();

            var agent = LlmAgent.builder()
                    .name("banking_assistant")
                    .description("Answers questions about beneficiaries")
                    .model(LangChain4j.builder().chatModel(model).modelName(modelName).build())
                    .instruction("""
                            Use myBeneficiaries to answer. "Pending" means any status
                            other than APPROVED or REJECTED. List each matching name
                            with its reason. Use only the tool's data. If the question
                            is about something else, say you can't help with it yet.
                            """)
                    .tools(FunctionTool.create(
                            new AssistantTools(service, auth.getName()), "myBeneficiaries"))
                    .build();

            var runner = new InMemoryRunner(agent);
            var session = runner.sessionService()
                    .createSession(runner.appName(), auth.getName()).blockingGet();
            var answer = new StringBuilder();
            runner.runAsync(auth.getName(), session.id(),
                            Content.fromParts(Part.fromText(body.question())))
                    .blockingForEach(event -> {
                        if (event.finalResponse()) answer.append(event.stringifyContent());
                    });
            return Map.of("answer", answer.toString());
        } catch (Exception e) {
            LoggerFactory.getLogger(getClass()).error("Assistant failed", e);
            return Map.of("answer", "The assistant is unavailable right now.");
        }
    }
}
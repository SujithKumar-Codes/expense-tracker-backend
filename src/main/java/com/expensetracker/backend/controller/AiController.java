package com.expensetracker.backend.controller;

import com.expensetracker.backend.service.ExpenseTextParserService;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/ai")
public class AiController {

    private final ExpenseTextParserService expenseTextParserService;
    private final ChatClient chatClient;
    private final List<ToolCallbackProvider> toolCallbackProviders;

    public AiController(ExpenseTextParserService expenseTextParserService,
                        @Autowired(required = false) ChatClient chatClient,
                        List<ToolCallbackProvider> toolCallbackProviders) {
        this.expenseTextParserService = expenseTextParserService;
        this.chatClient = chatClient;
        this.toolCallbackProviders = toolCallbackProviders;
    }

    @PostMapping(value = "/expense-text", consumes = MediaType.TEXT_PLAIN_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public Map<String, String> expenseText(@RequestBody(required = false) String prompt) {
        String normalizedPrompt = prompt == null ? "" : prompt.trim();

        if (normalizedPrompt.isBlank()) {
            return Map.of("response", "Please send a plain-text expense message such as: 'I spent $12 on coffee'.");
        }

        if (chatClient != null) {
            String aiResponse = chatClient.prompt()
                .system("You are an expense tracker assistant. Parse the user's expense message and respond clearly. If you can, use the available tools.")
                .user("Parse this expense message and help record it: " + normalizedPrompt)
                .tools(toolCallbackProviders.toArray(new ToolCallbackProvider[0]))
                .call()
                .content();

            return Map.of("response", aiResponse);
        }

        Map<String, Object> parsed = expenseTextParserService.parse(normalizedPrompt);

        return Map.of(
            "response",
            "Parsed expense: amount=" + parsed.get("amount") + ", category=" + parsed.get("category")
        );
    }

    @PostMapping("/expense-insights")
    public Map<String, String> expenseInsights(@RequestBody Map<String, String> request) {
        String prompt = request.getOrDefault("prompt", "Review my spending and summarize any concerns.");
        return Map.of("response", "This endpoint is currently available for plain-text expense parsing. Send a POST to /api/ai/expense-text with the expense message.");
    }
}

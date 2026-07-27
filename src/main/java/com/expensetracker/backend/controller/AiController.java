package com.expensetracker.backend.controller;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/ai")
@ConditionalOnProperty(prefix = "app.ai", name = "enabled", havingValue = "true")
@ConditionalOnBean(ChatClient.class)
public class AiController {

    private final ChatClient chatClient;
    private final List<ToolCallbackProvider> toolCallbackProviders;

    public AiController(ChatClient chatClient, List<ToolCallbackProvider> toolCallbackProviders) {
        this.chatClient = chatClient;
        this.toolCallbackProviders = toolCallbackProviders;
    }

    @PostMapping("/expense-insights")
    public Map<String, String> expenseInsights(@RequestBody Map<String, String> request) {
        String prompt = request.getOrDefault("prompt", "Review my spending and summarize any concerns.");

        String response = chatClient.prompt()
                .system("You are an expense tracker assistant. Use the available MCP tools when they are helpful, then answer clearly and briefly.")
                .user(prompt)
                .tools(toolCallbackProviders.toArray())
                .call()
                .content();

        return Map.of("response", response);
    }
}

package com.expensetracker.backend.ai;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnProperty(prefix = "app.ai", name = "enabled", havingValue = "true")
public class ExpenseAiConfiguration {

    @Bean
    @ConditionalOnBean(ChatModel.class)
    public ChatClient expenseChatClient(ChatModel chatModel) {
        return ChatClient.builder(chatModel).build();
    }
}

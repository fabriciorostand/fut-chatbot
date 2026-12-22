package com.chatbot.bula.configs.ai;

import com.chatbot.bula.configs.ai.model.LlmCallClients;
import com.chatbot.bula.configs.langfuse.LlmCall;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;

@Configuration
public class ClauseConfig {

    @Value("classpath:ai/prompts/clauses-system.st")
    private Resource systemPrompt;

    @Bean
    public ChatClient clausesChatClient(LlmCallClients llmCallClients, ChatMemory chatMemory) {
        return llmCallClients.builderFor(LlmCall.ANSWER_CLAUSES)
                .defaultSystem(systemPrompt)
                .defaultAdvisors(advisors -> advisors
                        .advisors(MessageChatMemoryAdvisor.builder(chatMemory).build()))
                .build();
    }

}

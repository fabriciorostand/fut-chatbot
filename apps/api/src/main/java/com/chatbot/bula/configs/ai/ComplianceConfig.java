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
public class ComplianceConfig {

    @Value("classpath:ai/prompts/requirements-comparison.st")
    private Resource comparisonPrompt;

    @Value("classpath:ai/prompts/compliance-system.st")
    private Resource systemPrompt;

    @Bean
    public ChatClient requirementsComparisonChatClient(LlmCallClients llmCallClients) {
        return llmCallClients.builderFor(LlmCall.COMPARE_REQUIREMENTS)
                .defaultSystem(comparisonPrompt)
                .build();
    }

    @Bean
    public ChatClient complianceChatClient(LlmCallClients llmCallClients, ChatMemory chatMemory) {
        return llmCallClients.builderFor(LlmCall.ANSWER_COMPLIANCE)
                .defaultSystem(systemPrompt)
                .defaultAdvisors(advisors -> advisors
                        .advisors(MessageChatMemoryAdvisor.builder(chatMemory).build()))
                .build();
    }

}

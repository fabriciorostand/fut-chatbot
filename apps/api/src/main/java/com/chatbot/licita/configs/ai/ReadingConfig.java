package com.chatbot.licita.configs.ai;

import com.chatbot.licita.configs.ai.model.LlmCallClients;
import com.chatbot.licita.configs.langfuse.LlmCall;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;

@Configuration
public class ReadingConfig {

    @Value("classpath:ai/prompts/requirements-reading.st")
    private Resource requirementsPrompt;

    @Value("classpath:ai/prompts/clauses-reading.st")
    private Resource clausesPrompt;

    @Value("classpath:ai/prompts/clauses-evaluation.st")
    private Resource evaluationPrompt;

    @Value("classpath:ai/prompts/inconsistencies-reading.st")
    private Resource inconsistenciesPrompt;

    @Bean
    public ChatClient requirementsReadingChatClient(LlmCallClients llmCallClients) {
        return llmCallClients.builderFor(LlmCall.READ_WHOLE_FILE)
                .defaultSystem(requirementsPrompt)
                .build();
    }

    @Bean
    public ChatClient clausesReadingChatClient(LlmCallClients llmCallClients) {
        return llmCallClients.builderFor(LlmCall.READ_CLAUSES)
                .defaultSystem(clausesPrompt)
                .build();
    }

    @Bean
    public ChatClient clausesEvaluationChatClient(LlmCallClients llmCallClients) {
        return llmCallClients.builderFor(LlmCall.EVALUATE_CLAUSES)
                .defaultSystem(evaluationPrompt)
                .build();
    }

    @Bean
    public ChatClient inconsistenciesReadingChatClient(LlmCallClients llmCallClients) {
        return llmCallClients.builderFor(LlmCall.READ_INCONSISTENCIES)
                .defaultSystem(inconsistenciesPrompt)
                .build();
    }

}

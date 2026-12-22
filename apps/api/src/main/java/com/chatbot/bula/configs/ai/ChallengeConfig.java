package com.chatbot.bula.configs.ai;

import com.chatbot.bula.configs.ai.model.LlmCallClients;
import com.chatbot.bula.configs.langfuse.LlmCall;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;

@Configuration
public class ChallengeConfig {

    @Value("classpath:ai/prompts/challenge-understanding.st")
    private Resource understandingPrompt;

    @Value("classpath:ai/prompts/challenge-deadline.st")
    private Resource deadlinePrompt;

    @Value("classpath:ai/prompts/challenge-drafting.st")
    private Resource draftingPrompt;

    @Bean
    public ChatClient challengeUnderstandingChatClient(LlmCallClients llmCallClients) {
        return llmCallClients.builderFor(LlmCall.UNDERSTAND_CHALLENGE)
                .build();
    }

    @Bean
    public PromptTemplate challengeUnderstandingTemplate() {
        return new PromptTemplate(understandingPrompt);
    }

    @Bean
    public ChatClient challengeDeadlineChatClient(LlmCallClients llmCallClients) {
        return llmCallClients.builderFor(LlmCall.READ_CHALLENGE_DEADLINE)
                .build();
    }

    @Bean
    public PromptTemplate challengeDeadlineTemplate() {
        return new PromptTemplate(deadlinePrompt);
    }

    @Bean
    public ChatClient challengeDraftingChatClient(LlmCallClients llmCallClients, ChatMemory chatMemory) {
        return llmCallClients.builderFor(LlmCall.DRAFT_CHALLENGE)
                .defaultSystem(draftingPrompt)
                .defaultAdvisors(advisors -> advisors
                        .advisors(MessageChatMemoryAdvisor.builder(chatMemory).build()))
                .build();
    }

}

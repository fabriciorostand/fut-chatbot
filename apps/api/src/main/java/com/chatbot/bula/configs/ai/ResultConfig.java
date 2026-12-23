package com.chatbot.bula.configs.ai;

import com.chatbot.bula.configs.ai.model.LlmCallClients;
import com.chatbot.bula.configs.langfuse.LlmCall;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;

@Configuration
public class ResultConfig {

    @Value("classpath:ai/prompts/results-system.st")
    private Resource systemPrompt;

    @Value("classpath:ai/prompts/asked-bidding.st")
    private Resource askedBiddingPrompt;

    @Value("classpath:ai/prompts/agency-choice.st")
    private Resource agencyChoicePrompt;

    @Bean
    public ChatClient resultsChatClient(LlmCallClients llmCallClients) {
        return llmCallClients.builderFor(LlmCall.ANSWER_RESULTS)
                .defaultSystem(systemPrompt)
                .build();
    }

    @Bean
    public ChatClient publishedBiddingChatClient(LlmCallClients llmCallClients) {
        return llmCallClients.builderFor(LlmCall.FIND_PUBLISHED_BIDDING)
                .build();
    }

    @Bean
    public PromptTemplate askedBiddingTemplate() {
        return new PromptTemplate(askedBiddingPrompt);
    }

    @Bean
    public PromptTemplate agencyChoiceTemplate() {
        return new PromptTemplate(agencyChoicePrompt);
    }

}

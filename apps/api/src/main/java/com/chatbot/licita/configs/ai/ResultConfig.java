package com.chatbot.licita.configs.ai;

import com.chatbot.licita.configs.ai.model.LlmCallClients;
import com.chatbot.licita.configs.langfuse.LlmCall;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;

@Configuration
public class ResultConfig {

    @Value("classpath:ai/prompts/agency-choice.st")
    private Resource agencyChoicePrompt;

    @Bean
    public ChatClient publishedBiddingChatClient(LlmCallClients llmCallClients) {
        return llmCallClients.builderFor(LlmCall.FIND_PUBLISHED_BIDDING)
                .build();
    }

    @Bean
    public PromptTemplate agencyChoiceTemplate() {
        return new PromptTemplate(agencyChoicePrompt);
    }

}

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
public class SimilarBiddingConfig {

    @Value("classpath:ai/prompts/similar-bidding-choice.st")
    private Resource similarBiddingChoicePrompt;

    @Bean
    public ChatClient similarBiddingChoiceChatClient(LlmCallClients llmCallClients) {
        return llmCallClients.builderFor(LlmCall.FIND_SIMILAR_BIDDINGS)
                .build();
    }

    @Bean
    public PromptTemplate similarBiddingChoiceTemplate() {
        return new PromptTemplate(similarBiddingChoicePrompt);
    }

}

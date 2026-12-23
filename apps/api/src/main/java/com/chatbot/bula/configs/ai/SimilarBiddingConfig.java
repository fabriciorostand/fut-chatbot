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
public class SimilarBiddingConfig {

    @Value("classpath:ai/prompts/similar-biddings-system.st")
    private Resource systemPrompt;

    @Value("classpath:ai/prompts/sought-subject.st")
    private Resource soughtSubjectPrompt;

    @Value("classpath:ai/prompts/similar-bidding-choice.st")
    private Resource similarBiddingChoicePrompt;

    @Bean
    public ChatClient similarBiddingsChatClient(LlmCallClients llmCallClients) {
        return llmCallClients.builderFor(LlmCall.ANSWER_SIMILAR_BIDDINGS)
                .defaultSystem(systemPrompt)
                .build();
    }

    @Bean
    public ChatClient soughtSubjectChatClient(LlmCallClients llmCallClients) {
        return llmCallClients.builderFor(LlmCall.FIND_SOUGHT_SUBJECT)
                .build();
    }

    @Bean
    public PromptTemplate soughtSubjectTemplate() {
        return new PromptTemplate(soughtSubjectPrompt);
    }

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

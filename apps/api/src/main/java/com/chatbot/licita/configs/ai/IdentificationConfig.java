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
public class IdentificationConfig {

    @Value("classpath:ai/prompts/document-start.st")
    private Resource documentStartPrompt;

    @Value("classpath:ai/prompts/bidding-details.st")
    private Resource biddingDetailsPrompt;

    @Value("classpath:ai/prompts/estimated-value.st")
    private Resource estimatedValuePrompt;

    @Value("classpath:ai/prompts/same-agency.st")
    private Resource sameAgencyPrompt;

    @Value("classpath:ai/prompts/terms-notice.st")
    private Resource termsNoticePrompt;

    @Bean
    public ChatClient identificationChatClient(LlmCallClients llmCallClients) {
        return llmCallClients.builderFor(LlmCall.IDENTIFY_FILE)
                .build();
    }

    @Bean
    public PromptTemplate documentStartTemplate() {
        return new PromptTemplate(documentStartPrompt);
    }

    @Bean
    public PromptTemplate biddingDetailsTemplate() {
        return new PromptTemplate(biddingDetailsPrompt);
    }

    @Bean
    public PromptTemplate estimatedValueTemplate() {
        return new PromptTemplate(estimatedValuePrompt);
    }

    @Bean
    public PromptTemplate sameAgencyTemplate() {
        return new PromptTemplate(sameAgencyPrompt);
    }

    @Bean
    public PromptTemplate termsNoticeTemplate() {
        return new PromptTemplate(termsNoticePrompt);
    }

}

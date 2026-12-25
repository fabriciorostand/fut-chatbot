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
public class ChallengeConfig {

    @Value("classpath:ai/prompts/challenge-deadline.st")
    private Resource deadlinePrompt;

    @Bean
    public ChatClient challengeDeadlineChatClient(LlmCallClients llmCallClients) {
        return llmCallClients.builderFor(LlmCall.READ_CHALLENGE_DEADLINE)
                .build();
    }

    @Bean
    public PromptTemplate challengeDeadlineTemplate() {
        return new PromptTemplate(deadlinePrompt);
    }

}

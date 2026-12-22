package com.chatbot.bula.configs.ai;

import com.chatbot.bula.configs.ai.model.LlmCallClients;
import com.chatbot.bula.configs.langfuse.LlmCall;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;

@Configuration
public class ReadingConfig {

    @Value("classpath:ai/prompts/requirements-reading.st")
    private Resource requirementsPrompt;

    @Bean
    public ChatClient requirementsReadingChatClient(LlmCallClients llmCallClients) {
        return llmCallClients.builderFor(LlmCall.READ_WHOLE_FILE)
                .defaultSystem(requirementsPrompt)
                .build();
    }

}

package com.chatbot.bula.configs.ai;

import com.chatbot.bula.configs.ai.model.LlmCallClients;
import com.chatbot.bula.configs.langfuse.LlmCall;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ReadingConfig {

    @Bean
    public ChatClient readingChatClient(LlmCallClients llmCallClients) {
        return llmCallClients.builderFor(LlmCall.READ_WHOLE_FILE)
                .build();
    }

}

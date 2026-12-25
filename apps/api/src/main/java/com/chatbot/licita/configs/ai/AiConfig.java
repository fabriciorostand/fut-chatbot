package com.chatbot.licita.configs.ai;

import com.chatbot.licita.configs.ai.model.LlmCallClients;
import com.chatbot.licita.configs.ai.model.LlmCallProperties;
import com.chatbot.licita.configs.langfuse.LlmCall;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.chat.memory.repository.jdbc.JdbcChatMemoryRepository;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;

@Configuration
@EnableConfigurationProperties({LlmCallProperties.class, RetrievalProperties.class, FileExcerptProperties.class})
public class AiConfig {

    @Value("classpath:ai/prompts/title-prompt.st")
    private Resource titlePrompt;

    @Value("${rag.query-expansion-prompt}")
    private Resource queryExpansionPrompt;

    @Value("classpath:ai/prompts/reference-extraction.st")
    private Resource referenceExtractionPrompt;

    @Bean
    public ChatMemory chatMemory(JdbcChatMemoryRepository repository) {
        return MessageWindowChatMemory.builder()
                .chatMemoryRepository(repository)
                .maxMessages(15)
                .build();
    }

    @Bean
    public ChatClient titleChatClient(LlmCallClients llmCallClients) {
        return llmCallClients.builderFor(LlmCall.GENERATE_TITLE)
                .defaultSystem(titlePrompt)
                .build();
    }

    @Bean
    public PromptTemplate queryExpansionTemplate() {
        return new PromptTemplate(queryExpansionPrompt);
    }

    @Bean
    public ChatClient expansionChatClient(LlmCallClients llmCallClients) {
        return llmCallClients.builderFor(LlmCall.EXPAND_SEARCH)
                .build();
    }

    @Bean
    public ChatClient referenceChatClient(LlmCallClients llmCallClients) {
        return llmCallClients.builderFor(LlmCall.EXTRACT_REFERENCES)
                .build();
    }

    @Bean
    public PromptTemplate referenceExtractionTemplate() {
        return new PromptTemplate(referenceExtractionPrompt);
    }

}

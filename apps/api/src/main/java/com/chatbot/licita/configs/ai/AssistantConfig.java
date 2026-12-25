package com.chatbot.licita.configs.ai;

import com.chatbot.licita.configs.ai.model.LlmCallClients;
import com.chatbot.licita.configs.langfuse.LlmCall;
import com.chatbot.licita.domains.assistant.ToolRoundsAdvisor;
import com.chatbot.licita.domains.assistant.tools.AssistantTool;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;

import java.util.List;

@Configuration
@EnableConfigurationProperties(AssistantProperties.class)
public class AssistantConfig {

    @Value("classpath:ai/prompts/assistant-system.st")
    private Resource systemPrompt;

    @Value("classpath:ai/prompts/refusal.st")
    private Resource refusalPrompt;

    @Value("classpath:ai/prompts/last-tool-round.st")
    private Resource lastToolRoundPrompt;

    @Value("classpath:ai/prompts/file-message.st")
    private Resource fileMessagePrompt;

    @Value("classpath:ai/prompts/missing-notice.st")
    private Resource missingNoticePrompt;

    @Bean
    public ToolRoundsAdvisor toolRoundsAdvisor(ToolCallingManager toolCallingManager, AssistantProperties properties) {
        String lastRoundMessage = new PromptTemplate(lastToolRoundPrompt).render();

        return new ToolRoundsAdvisor(toolCallingManager, properties.maxToolRounds(), lastRoundMessage);
    }

    @Bean
    public ChatClient assistantChatClient(LlmCallClients llmCallClients,
                                          ChatMemory chatMemory,
                                          ToolRoundsAdvisor toolRoundsAdvisor,
                                          List<AssistantTool> tools) {
        String refusal = new PromptTemplate(refusalPrompt).render();

        return llmCallClients.builderFor(LlmCall.CONDUCT_CHAT)
                .defaultSystem(system -> system
                        .text(systemPrompt)
                        .param("refusal", refusal))
                .defaultTools(tools.toArray())
                .defaultAdvisors(advisors -> advisors
                        .advisors(
                                MessageChatMemoryAdvisor.builder(chatMemory).build(),
                                toolRoundsAdvisor
                        ))
                .build();
    }

    @Bean
    public PromptTemplate fileMessageTemplate() {
        return new PromptTemplate(fileMessagePrompt);
    }

    @Bean
    public PromptTemplate missingNoticeTemplate() {
        return new PromptTemplate(missingNoticePrompt);
    }

}

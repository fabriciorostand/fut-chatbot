package com.chatbot.licita.configs.ai;

import com.chatbot.licita.configs.ai.model.LlmCallClients;
import com.chatbot.licita.configs.langfuse.LlmCall;
import com.chatbot.licita.domains.biddingresult.subagent.PncpSubagentTools;
import io.micrometer.observation.ObservationRegistry;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.client.advisor.ToolCallingAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.tool.execution.ToolExecutionExceptionProcessor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;

@Configuration
@EnableConfigurationProperties(PncpSubagentProperties.class)
public class PncpSubagentConfig {

    @Value("classpath:ai/prompts/pncp-subagent-system.st")
    private Resource systemPrompt;

    @Bean
    public ToolCallingAdvisor pncpSubagentToolCallingAdvisor(PncpSubagentProperties properties,
                                                             ToolExecutionExceptionProcessor toolExecutionExceptionProcessor,
                                                             ObservationRegistry observationRegistry) {
        ToolCallingManager toolCallingManager = ToolCallingManager.builder()
                .maxTotalToolCalls(properties.maxToolCalls())
                .toolExecutionExceptionProcessor(toolExecutionExceptionProcessor)
                .observationRegistry(observationRegistry)
                .build();

        return ToolCallingAdvisor.builder()
                .toolCallingManager(toolCallingManager)
                .build();
    }

    @Bean
    public ChatClient pncpSubagentChatClient(LlmCallClients llmCallClients,
                                             ChatMemory chatMemory,
                                             ToolCallingAdvisor pncpSubagentToolCallingAdvisor,
                                             PncpSubagentTools pncpSubagentTools) {
        return llmCallClients.builderFor(LlmCall.CONSULT_PNCP)
                .defaultSystem(systemPrompt)
                .defaultTools(pncpSubagentTools)
                .defaultAdvisors(advisors -> advisors
                        .advisors(
                                MessageChatMemoryAdvisor.builder(chatMemory).build(),
                                pncpSubagentToolCallingAdvisor
                        ))
                .build();
    }

}

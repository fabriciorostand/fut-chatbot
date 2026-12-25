package com.chatbot.bula.configs.ai;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "ai.assistant")
public record AssistantProperties(

        int maxToolRounds

) {
}

package com.chatbot.licita.configs.ai;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "ai.file-excerpt")
public record FileExcerptProperties(

        int maxCharacters

) {
}

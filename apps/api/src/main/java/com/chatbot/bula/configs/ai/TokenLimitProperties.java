package com.chatbot.bula.configs.ai;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "ai.max-tokens")
public record TokenLimitProperties(

        Integer queryTransformation,
        Integer referenceExtraction,
        Integer requestClassification,
        Integer biddingMention

) {
}

package com.chatbot.licita.configs.pncp;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "pncp")
public record PncpProperties(

        String baseUrl,
        Duration timeout

) {
}

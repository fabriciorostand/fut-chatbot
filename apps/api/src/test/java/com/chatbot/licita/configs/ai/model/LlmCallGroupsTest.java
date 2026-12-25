package com.chatbot.licita.configs.ai.model;

import com.chatbot.licita.configs.langfuse.LlmCall;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.bind.PropertySourcesPlaceholdersResolver;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.ResourcePropertySource;

import java.io.IOException;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LlmCallGroupsTest {

    private static final Map<String, Object> ENVIRONMENT = Map.ofEntries(
            Map.entry("AI_CONDUCT_CHAT_PROVIDER", "openrouter"),
            Map.entry("AI_CONDUCT_CHAT_MODEL", "condutor"),
            Map.entry("AI_EXPAND_SEARCH_PROVIDER", "ollama"),
            Map.entry("AI_EXPAND_SEARCH_MODEL", "interno"),
            Map.entry("AI_EXTRACT_REFERENCES_PROVIDER", "ollama"),
            Map.entry("AI_EXTRACT_REFERENCES_MODEL", "interno"),
            Map.entry("AI_FIND_PUBLISHED_BIDDING_PROVIDER", "ollama"),
            Map.entry("AI_FIND_PUBLISHED_BIDDING_MODEL", "interno"),
            Map.entry("AI_FIND_SIMILAR_BIDDINGS_PROVIDER", "gemini"),
            Map.entry("AI_FIND_SIMILAR_BIDDINGS_MODEL", "semelhantes"),
            Map.entry("AI_GENERATE_TITLE_PROVIDER", "ollama"),
            Map.entry("AI_GENERATE_TITLE_MODEL", "interno"),
            Map.entry("AI_IDENTIFY_FILE_PROVIDER", "ollama"),
            Map.entry("AI_IDENTIFY_FILE_MODEL", "interno"),
            Map.entry("AI_COMPARE_REQUIREMENTS_PROVIDER", "gemini"),
            Map.entry("AI_COMPARE_REQUIREMENTS_MODEL", "comparador"),
            Map.entry("AI_READ_CHALLENGE_DEADLINE_PROVIDER", "ollama"),
            Map.entry("AI_READ_CHALLENGE_DEADLINE_MODEL", "interno"),
            Map.entry("AI_EVALUATE_CLAUSES_PROVIDER", "gemini"),
            Map.entry("AI_EVALUATE_CLAUSES_MODEL", "avaliador"),
            Map.entry("AI_READING_PROVIDER", "gemini"),
            Map.entry("AI_READING_MODEL", "leitura")
    );

    @Test
    void eachCallUsesItsOwnModelAndReadingsShareOne() throws IOException {
        LlmCallProperties properties = bind();

        assertEquals(new LlmCallSettings(AiProvider.OPENROUTER, "condutor", 16000, "medium", 32768), properties.settingsOf(LlmCall.CONDUCT_CHAT));
        assertEquals(new LlmCallSettings(AiProvider.OLLAMA, "interno", 500, null, null), properties.settingsOf(LlmCall.FIND_PUBLISHED_BIDDING));
        assertEquals(new LlmCallSettings(AiProvider.GEMINI, "comparador", 3000, "none", 32768), properties.settingsOf(LlmCall.COMPARE_REQUIREMENTS));
        assertEquals(new LlmCallSettings(AiProvider.OLLAMA, "interno", null, null, null), properties.settingsOf(LlmCall.READ_CHALLENGE_DEADLINE));
        assertEquals(new LlmCallSettings(AiProvider.GEMINI, "leitura", null, null, null), properties.settingsOf(LlmCall.READ_WHOLE_FILE));
        assertEquals(new LlmCallSettings(AiProvider.GEMINI, "leitura", null, null, null), properties.settingsOf(LlmCall.READ_CLAUSES));
        assertEquals(new LlmCallSettings(AiProvider.GEMINI, "leitura", null, null, null), properties.settingsOf(LlmCall.READ_INCONSISTENCIES));
        assertEquals(new LlmCallSettings(AiProvider.GEMINI, "avaliador", 16000, null, null), properties.settingsOf(LlmCall.EVALUATE_CLAUSES));
        assertEquals(new LlmCallSettings(AiProvider.GEMINI, "semelhantes", 1500, "none", 32768), properties.settingsOf(LlmCall.FIND_SIMILAR_BIDDINGS));
    }

    private LlmCallProperties bind() throws IOException {
        StandardEnvironment environment = new StandardEnvironment();
        environment.getPropertySources()
                .addFirst(new MapPropertySource("env", ENVIRONMENT));
        environment.getPropertySources()
                .addLast(new ResourcePropertySource(new ClassPathResource("application.properties")));

        Binder binder = new Binder(ConfigurationPropertySources.get(environment), new PropertySourcesPlaceholdersResolver(environment));

        return binder.bind("ai", LlmCallProperties.class)
                .get();
    }

}

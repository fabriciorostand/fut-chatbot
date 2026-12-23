package com.chatbot.bula.configs.ai.model;

import com.chatbot.bula.configs.langfuse.LlmCall;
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
            Map.entry("AI_CLASSIFY_REQUEST_PROVIDER", "ollama"),
            Map.entry("AI_CLASSIFY_REQUEST_MODEL", "classificador"),
            Map.entry("AI_REWRITE_QUESTION_PROVIDER", "ollama"),
            Map.entry("AI_REWRITE_QUESTION_MODEL", "interno"),
            Map.entry("AI_EXPAND_SEARCH_PROVIDER", "ollama"),
            Map.entry("AI_EXPAND_SEARCH_MODEL", "interno"),
            Map.entry("AI_EXTRACT_REFERENCES_PROVIDER", "ollama"),
            Map.entry("AI_EXTRACT_REFERENCES_MODEL", "interno"),
            Map.entry("AI_FIND_FILE_SUBJECT_PROVIDER", "ollama"),
            Map.entry("AI_FIND_FILE_SUBJECT_MODEL", "interno"),
            Map.entry("AI_FIND_MENTIONED_BIDDINGS_PROVIDER", "ollama"),
            Map.entry("AI_FIND_MENTIONED_BIDDINGS_MODEL", "interno"),
            Map.entry("AI_FIND_SIMILAR_BIDDINGS_PROVIDER", "gemini"),
            Map.entry("AI_FIND_SIMILAR_BIDDINGS_MODEL", "semelhantes"),
            Map.entry("AI_GENERATE_TITLE_PROVIDER", "ollama"),
            Map.entry("AI_GENERATE_TITLE_MODEL", "interno"),
            Map.entry("AI_IDENTIFY_FILE_PROVIDER", "ollama"),
            Map.entry("AI_IDENTIFY_FILE_MODEL", "interno"),
            Map.entry("AI_COMPARE_REQUIREMENTS_PROVIDER", "gemini"),
            Map.entry("AI_COMPARE_REQUIREMENTS_MODEL", "comparador"),
            Map.entry("AI_UNDERSTAND_CHALLENGE_PROVIDER", "ollama"),
            Map.entry("AI_UNDERSTAND_CHALLENGE_MODEL", "interno"),
            Map.entry("AI_READ_CHALLENGE_DEADLINE_PROVIDER", "ollama"),
            Map.entry("AI_READ_CHALLENGE_DEADLINE_MODEL", "interno"),
            Map.entry("AI_DRAFT_PROVIDER", "gemini"),
            Map.entry("AI_DRAFT_MODEL", "redator"),
            Map.entry("AI_EVALUATE_CLAUSES_PROVIDER", "gemini"),
            Map.entry("AI_EVALUATE_CLAUSES_MODEL", "avaliador"),
            Map.entry("AI_ANSWER_PROVIDER", "groq"),
            Map.entry("AI_ANSWER_MODEL", "resposta"),
            Map.entry("AI_ANSWER_COSTS_PROVIDER", "gemini"),
            Map.entry("AI_ANSWER_COSTS_MODEL", "custos"),
            Map.entry("AI_ANSWER_RECOMMENDATION_PROVIDER", "gemini"),
            Map.entry("AI_ANSWER_RECOMMENDATION_MODEL", "recomendador"),
            Map.entry("AI_READING_PROVIDER", "gemini"),
            Map.entry("AI_READING_MODEL", "leitura")
    );

    @Test
    void answerCallsShareTheAnswerModelAndReadingUsesTheReadingModel() throws IOException {
        LlmCallProperties properties = bind();

        assertEquals(new LlmCallSettings(AiProvider.GROQ, "resposta", null), properties.settingsOf(LlmCall.ANSWER_QUESTION));
        assertEquals(new LlmCallSettings(AiProvider.GROQ, "resposta", null), properties.settingsOf(LlmCall.ANSWER_FILES));
        assertEquals(new LlmCallSettings(AiProvider.GROQ, "resposta", null), properties.settingsOf(LlmCall.ANSWER_FILE_QUESTION));
        assertEquals(new LlmCallSettings(AiProvider.GROQ, "resposta", null), properties.settingsOf(LlmCall.ANSWER_COMPANY_QUESTION));
        assertEquals(new LlmCallSettings(AiProvider.GROQ, "resposta", 3000), properties.settingsOf(LlmCall.ANSWER_REQUIREMENTS));
        assertEquals(new LlmCallSettings(AiProvider.GROQ, "resposta", null), properties.settingsOf(LlmCall.ANSWER_COMPLIANCE));
        assertEquals(new LlmCallSettings(AiProvider.GROQ, "resposta", null), properties.settingsOf(LlmCall.ANSWER_TEAM));
        assertEquals(new LlmCallSettings(AiProvider.GROQ, "resposta", 3000), properties.settingsOf(LlmCall.ANSWER_CLAUSES));
        assertEquals(new LlmCallSettings(AiProvider.GROQ, "resposta", 3000), properties.settingsOf(LlmCall.ANSWER_INCONSISTENCIES));
        assertEquals(new LlmCallSettings(AiProvider.GROQ, "resposta", null), properties.settingsOf(LlmCall.ANSWER_RESULTS));
        assertEquals(new LlmCallSettings(AiProvider.GROQ, "resposta", 3000), properties.settingsOf(LlmCall.ANSWER_SIMILAR_BIDDINGS));
        assertEquals(new LlmCallSettings(AiProvider.GEMINI, "custos", null), properties.settingsOf(LlmCall.ANSWER_COSTS));
        assertEquals(new LlmCallSettings(AiProvider.GEMINI, "recomendador", null), properties.settingsOf(LlmCall.ANSWER_RECOMMENDATION));
        assertEquals(new LlmCallSettings(AiProvider.GEMINI, "comparador", 3000), properties.settingsOf(LlmCall.COMPARE_REQUIREMENTS));
        assertEquals(new LlmCallSettings(AiProvider.OLLAMA, "interno", null), properties.settingsOf(LlmCall.UNDERSTAND_CHALLENGE));
        assertEquals(new LlmCallSettings(AiProvider.OLLAMA, "interno", null), properties.settingsOf(LlmCall.READ_CHALLENGE_DEADLINE));
        assertEquals(new LlmCallSettings(AiProvider.GEMINI, "redator", null), properties.settingsOf(LlmCall.DRAFT_CHALLENGE));
        assertEquals(new LlmCallSettings(AiProvider.GEMINI, "leitura", null), properties.settingsOf(LlmCall.READ_WHOLE_FILE));
        assertEquals(new LlmCallSettings(AiProvider.GEMINI, "leitura", null), properties.settingsOf(LlmCall.READ_CLAUSES));
        assertEquals(new LlmCallSettings(AiProvider.GEMINI, "leitura", null), properties.settingsOf(LlmCall.READ_INCONSISTENCIES));
        assertEquals(new LlmCallSettings(AiProvider.GEMINI, "avaliador", 8000), properties.settingsOf(LlmCall.EVALUATE_CLAUSES));
        assertEquals(new LlmCallSettings(AiProvider.GEMINI, "semelhantes", 1500), properties.settingsOf(LlmCall.FIND_SIMILAR_BIDDINGS));
        assertEquals(new LlmCallSettings(AiProvider.OLLAMA, "classificador", 300), properties.settingsOf(LlmCall.CLASSIFY_REQUEST));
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

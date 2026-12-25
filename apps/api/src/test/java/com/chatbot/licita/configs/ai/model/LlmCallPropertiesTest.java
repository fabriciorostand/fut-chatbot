package com.chatbot.licita.configs.ai.model;

import com.chatbot.licita.configs.langfuse.LlmCall;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;

class LlmCallPropertiesTest {

    private static final LlmCallSettings OLLAMA = new LlmCallSettings(AiProvider.OLLAMA, "qwen3:4b-instruct", null, null, null);

    @Test
    void givesTheSettingsOfEachCall() {
        Map<LlmCall, LlmCallSettings> calls = allCalls();
        LlmCallSettings reading = new LlmCallSettings(AiProvider.GEMINI, "gemini-3.5-flash-lite", null, null, null);
        calls.put(LlmCall.READ_WHOLE_FILE, reading);

        LlmCallProperties properties = new LlmCallProperties(calls);

        assertEquals(reading, properties.settingsOf(LlmCall.READ_WHOLE_FILE));
        assertEquals(OLLAMA, properties.settingsOf(LlmCall.CONDUCT_CHAT));
    }

    @Test
    void refusesACallWithoutSettings() {
        Map<LlmCall, LlmCallSettings> calls = allCalls();
        calls.remove(LlmCall.GENERATE_TITLE);

        assertThatThrownBy(() -> new LlmCallProperties(calls))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("GENERATE_TITLE");
    }

    private Map<LlmCall, LlmCallSettings> allCalls() {
        return Arrays.stream(LlmCall.values())
                .collect(Collectors.toMap(Function.identity(), call -> OLLAMA, (first, second) -> first,
                        () -> new EnumMap<>(LlmCall.class)));
    }

}

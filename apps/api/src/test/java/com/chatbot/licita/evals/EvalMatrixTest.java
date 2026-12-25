package com.chatbot.licita.evals;

import com.chatbot.licita.configs.langfuse.LlmCall;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;

class EvalMatrixTest {

    @Test
    void usesTheModelForEveryCallExceptTheFixedOnes() {
        EvalMatrix matrix = new EvalMatrix(1,
                Map.of("ollama", List.of("qwen3:4b-instruct")),
                Map.of("reading", Map.of("gemini", List.of("gemini-3.5-flash-lite"))),
                Map.of(),
                List.of());

        EvalConfig config = matrix.configs().get(0);

        assertEquals("qwen3:4b-instruct", config.name());
        assertThat(config.arguments())
                .contains("--ai.calls.conduct-chat.provider=ollama", "--ai.calls.conduct-chat.model=qwen3:4b-instruct")
                .contains("--ai.calls.read-whole-file.provider=gemini", "--ai.calls.read-whole-file.model=gemini-3.5-flash-lite",
                        "--ai.calls.read-clauses.provider=gemini", "--ai.calls.read-clauses.model=gemini-3.5-flash-lite")
                .hasSize(LlmCall.values().length * 2);
    }

    @Test
    void createsOneConfigForEachModelOfAVariedCall() {
        EvalMatrix matrix = new EvalMatrix(1,
                Map.of("ollama", List.of("qwen3:4b-instruct")),
                Map.of("conduct-chat", Map.of("ollama", List.of("qwen3:4b-instruct", "gemma3:4b"))),
                Map.of(),
                List.of());

        List<String> names = matrix.configs()
                .stream()
                .map(EvalConfig::name)
                .toList();

        assertEquals(List.of("qwen3:4b-instruct · qwen3:4b-instruct", "qwen3:4b-instruct · gemma3:4b"), names);
    }

    @Test
    void rejectsAnUnknownCall() {
        assertThatThrownBy(() -> new EvalMatrix(1,
                Map.of("ollama", List.of("qwen3:4b-instruct")),
                Map.of("answer-question", Map.of("groq", List.of("llama-3.1-8b-instant"))),
                Map.of(),
                List.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("answer-question");
    }

}

package com.chatbot.bula.evals;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;

class EvalMatrixTest {

    @Test
    void usesTheModelForEveryCallExceptTheFixedOnes() {
        EvalMatrix matrix = new EvalMatrix(1,
                Map.of("ollama", List.of("qwen3:4b-instruct")),
                Map.of("read-whole-file", Map.of("gemini", List.of("gemini-3.5-flash-lite"))),
                Map.of(),
                List.of());

        EvalConfig config = matrix.configs().get(0);

        assertEquals("qwen3:4b-instruct", config.name());
        assertThat(config.arguments())
                .contains("--ai.calls.classify-request.provider=ollama", "--ai.calls.classify-request.model=qwen3:4b-instruct")
                .contains("--ai.calls.read-whole-file.provider=gemini", "--ai.calls.read-whole-file.model=gemini-3.5-flash-lite")
                .hasSize(26);
    }

    @Test
    void createsOneConfigForEachModelOfAVariedCall() {
        EvalMatrix matrix = new EvalMatrix(1,
                Map.of("ollama", List.of("qwen3:4b-instruct")),
                Map.of("classify-request", Map.of("ollama", List.of("qwen3:4b-instruct", "gemma3:4b"))),
                Map.of(),
                List.of());

        List<String> names = matrix.configs()
                .stream()
                .map(EvalConfig::name)
                .toList();

        assertEquals(List.of("qwen3:4b-instruct · qwen3:4b-instruct", "qwen3:4b-instruct · gemma3:4b"), names);
    }

}

package com.chatbot.bula.evals;

import com.chatbot.bula.configs.langfuse.LlmCall;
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
                .contains("--ai.calls.classify-request.provider=ollama", "--ai.calls.classify-request.model=qwen3:4b-instruct")
                .contains("--ai.calls.read-whole-file.provider=gemini", "--ai.calls.read-whole-file.model=gemini-3.5-flash-lite",
                        "--ai.calls.read-clauses.provider=gemini", "--ai.calls.read-clauses.model=gemini-3.5-flash-lite")
                .hasSize(LlmCall.values().length * 2);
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

    @Test
    void usesTheAnswerModelInEveryAnswerCall() {
        EvalMatrix matrix = new EvalMatrix(1,
                Map.of("ollama", List.of("qwen3:4b-instruct")),
                Map.of("answer", Map.of("groq", List.of("llama-3.1-8b-instant"))),
                Map.of(),
                List.of());

        assertThat(matrix.configs().get(0).arguments())
                .contains(
                        "--ai.calls.answer-question.model=llama-3.1-8b-instant",
                        "--ai.calls.answer-files.model=llama-3.1-8b-instant",
                        "--ai.calls.answer-file-question.model=llama-3.1-8b-instant",
                        "--ai.calls.answer-company-question.model=llama-3.1-8b-instant",
                        "--ai.calls.answer-requirements.model=llama-3.1-8b-instant",
                        "--ai.calls.answer-compliance.model=llama-3.1-8b-instant",
                        "--ai.calls.answer-team.model=llama-3.1-8b-instant",
                        "--ai.calls.answer-clauses.model=llama-3.1-8b-instant",
                        "--ai.calls.answer-inconsistencies.model=llama-3.1-8b-instant",
                        "--ai.calls.answer-results.model=llama-3.1-8b-instant",
                        "--ai.calls.answer-similar-biddings.model=llama-3.1-8b-instant",
                        "--ai.calls.answer-costs.model=qwen3:4b-instruct",
                        "--ai.calls.answer-recommendation.model=qwen3:4b-instruct",
                        "--ai.calls.classify-request.model=qwen3:4b-instruct"
                );
    }

    @Test
    void rejectsAnAnswerCallConfiguredOnItsOwn() {
        assertThatThrownBy(() -> new EvalMatrix(1,
                Map.of("ollama", List.of("qwen3:4b-instruct")),
                Map.of("answer-question", Map.of("groq", List.of("llama-3.1-8b-instant"))),
                Map.of(),
                List.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("answer-question");
    }

}

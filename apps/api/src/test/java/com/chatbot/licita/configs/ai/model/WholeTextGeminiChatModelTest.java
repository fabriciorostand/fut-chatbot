package com.chatbot.licita.configs.ai.model;

import com.google.genai.Client;
import com.google.genai.types.Candidate;
import com.google.genai.types.Content;
import com.google.genai.types.FinishReason;
import com.google.genai.types.Part;
import io.micrometer.observation.ObservationRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.google.genai.GoogleGenAiChatOptions;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

class WholeTextGeminiChatModelTest {

    private final WholeTextGeminiChatModel model = new WholeTextGeminiChatModel(
            Client.builder().apiKey("teste").build(),
            GoogleGenAiChatOptions.builder().model("gemini-teste").build(),
            ObservationRegistry.NOOP
    );

    @Test
    void joinsTheTextOfEveryPartInOneAnswer() {
        List<Generation> generations = model.responseCandidateToGeneration(candidateWith(
                Part.fromText("{\"evaluations\": [{\"reason\": \"prazo"),
                Part.fromText(" padrão\"}]}")
        ));

        assertThat(generations).extracting(generation -> generation.getOutput().getText())
                .containsExactly("{\"evaluations\": [{\"reason\": \"prazo padrão\"}]}");
    }

    @Test
    void leavesTheThoughtsOutOfTheAnswer() {
        List<Generation> generations = model.responseCandidateToGeneration(candidateWith(
                Part.builder().text("Vou avaliar as cláusulas.").thought(true).build(),
                Part.fromText("{\"evaluations\": []}")
        ));

        assertThat(generations).extracting(generation -> generation.getOutput().getText())
                .containsExactly("{\"evaluations\": []}");
    }

    @Test
    void keepsTheToolCallsNextToTheThoughts() {
        List<Generation> generations = model.responseCandidateToGeneration(candidateWith(
                Part.builder().text("Vou simular o lance.").thought(true).build(),
                Part.fromFunctionCall("simulateBid", Map.of("bid", 80000))
        ));

        assertThat(generations).hasSize(1);
        assertThat(generations.get(0).getOutput().getText()).isEmpty();
        assertThat(generations.get(0).getOutput().getToolCalls())
                .extracting(AssistantMessage.ToolCall::name, AssistantMessage.ToolCall::arguments)
                .containsExactly(tuple("simulateBid", "{\"bid\":80000}"));
    }

    private Candidate candidateWith(Part... parts) {
        return Candidate.builder()
                .content(Content.builder().role("model").parts(parts).build())
                .finishReason(new FinishReason(FinishReason.Known.STOP))
                .build();
    }

}

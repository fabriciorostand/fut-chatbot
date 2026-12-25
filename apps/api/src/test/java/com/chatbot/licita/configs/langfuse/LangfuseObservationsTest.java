package com.chatbot.licita.configs.langfuse;

import com.chatbot.licita.domains.chat.AnswerSources;
import com.chatbot.licita.rag.LegalReferences;
import io.micrometer.common.KeyValue;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationFilter;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.observation.ChatModelObservationContext;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.ai.tool.observation.ToolCallingObservationContext;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class LangfuseObservationsTest {

    private final ObservationFilter filter = new LangfuseObservations()
            .langfuseAttributes(mock(LegalReferences.class), mock(AnswerSources.class));

    @Test
    void showsTheToolsTheModelAskedForAndTheirResults() {
        AssistantMessage.ToolCall toolCall = new AssistantMessage.ToolCall("1", "function", "searchLaw", "{\"question\":\"prazo\"}");
        AssistantMessage asking = AssistantMessage.builder()
                .toolCalls(List.of(toolCall))
                .build();
        ToolResponseMessage found = ToolResponseMessage.builder()
                .responses(List.of(new ToolResponseMessage.ToolResponse("1", "searchLaw", "Art. 164")))
                .build();
        ChatModelObservationContext generation = ChatModelObservationContext.builder()
                .prompt(new Prompt(List.of(new UserMessage("Qual o prazo?"), asking, found)))
                .provider("openrouter")
                .build();
        generation.setResponse(new ChatResponse(List.of(new Generation(asking))));

        filter.map(generation);

        assertThat(valueOf(generation, "langfuse.observation.input")).contains("Qual o prazo?", "searchLaw: Art. 164");
        assertThat(valueOf(generation, "langfuse.observation.output")).contains("searchLaw{").contains("prazo");
    }

    @Test
    void describesEachToolConsultation() {
        ToolCallingObservationContext tool = ToolCallingObservationContext.builder()
                .toolDefinition(ToolDefinition.builder().name("searchLaw").description("Busca na lei").inputSchema("{}").build())
                .toolCallArguments("{\"question\":\"prazo\"}")
                .toolCallResult("Art. 164")
                .build();

        filter.map(tool);

        assertThat(tool.getContextualName()).isEqualTo("searchLaw");
        assertThat(valueOf(tool, "langfuse.observation.type")).isEqualTo("tool");
        assertThat(valueOf(tool, "langfuse.observation.input")).isEqualTo("{\"question\":\"prazo\"}");
        assertThat(valueOf(tool, "langfuse.observation.output")).isEqualTo("Art. 164");
    }

    private String valueOf(Observation.Context context, String key) {
        return context.getAllKeyValues()
                .stream()
                .filter(keyValue -> keyValue.getKey().equals(key))
                .map(KeyValue::getValue)
                .findFirst()
                .orElseThrow();
    }

}

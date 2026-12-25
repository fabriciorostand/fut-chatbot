package com.chatbot.licita.configs.langfuse;

import com.chatbot.licita.domains.chat.AnswerSources;
import com.chatbot.licita.domains.chat.ChatRequestContext;
import com.chatbot.licita.domains.chat.ChatRequestObservation;
import com.chatbot.licita.rag.LegalReferences;
import io.micrometer.common.KeyValue;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationFilter;
import io.micrometer.observation.ObservationView;
import org.springframework.ai.chat.client.advisor.observation.AdvisorObservationContext;
import org.springframework.ai.chat.client.observation.ChatClientObservationContext;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.observation.ChatModelObservationContext;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.observation.EmbeddingModelObservationContext;
import org.springframework.ai.tool.observation.ToolCallingObservationContext;
import org.springframework.ai.vectorstore.observation.VectorStoreObservationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

@Configuration
public class LangfuseObservations {

    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    @Bean
    public ObservationFilter langfuseAttributes(LegalReferences legalReferences, AnswerSources answerSources) {
        return context -> {
            if (context instanceof ChatModelObservationContext chat) {
                describeGeneration(chat);
            }

            if (context instanceof VectorStoreObservationContext search && search.getQueryResponse() != null) {
                describeRetrieval(search, legalReferences);
            }

            if (context instanceof ToolCallingObservationContext tool) {
                describeTool(tool);
            }

            if (context instanceof EmbeddingModelObservationContext) {
                typed(context, "embedding");
            }

            if (context instanceof ChatClientObservationContext || context instanceof AdvisorObservationContext) {
                typed(context, "chain");
            }

            if (context instanceof ChatRequestContext chatRequest) {
                describeChatRequest(chatRequest, answerSources);
            }

            if (ChatRequestObservation.CLIENT_DISCONNECTED.equals(context.getName())) {
                typed(context, "event");
            }

            return context;
        };
    }

    private void describeChatRequest(ChatRequestContext chatRequest, AnswerSources answerSources) {
        chatRequest.addHighCardinalityKeyValue(KeyValue.of("langfuse.observation.input", jsonMapper.writeValueAsString(chatRequest.getQuestion())));
        chatRequest.addHighCardinalityKeyValue(KeyValue.of("langfuse.observation.metadata.sources", jsonMapper.writeValueAsString(answerSources.of(chatRequest))));

        if (!chatRequest.getAnswer().isEmpty()) {
            chatRequest.addHighCardinalityKeyValue(KeyValue.of("langfuse.observation.output", jsonMapper.writeValueAsString(chatRequest.getAnswer().toString())));
        }

        if (chatRequest.getChatId() != null) {
            chatRequest.addHighCardinalityKeyValue(KeyValue.of("langfuse.session.id", chatRequest.getChatId().toString()));
        }

        if (chatRequest.getError() != null) {
            chatRequest.addHighCardinalityKeyValue(KeyValue.of("langfuse.observation.status_message", chatRequest.getError().toString()));
        }
    }

    private void describeGeneration(ChatModelObservationContext chat) {
        List<Map<String, String>> prompt = chat.getRequest()
                .getInstructions()
                .stream()
                .map(this::messageOf)
                .toList();

        typed(chat, "generation");
        currentCall(chat).ifPresent(call -> chat.setContextualName(call.getLabel()));
        chat.addHighCardinalityKeyValue(KeyValue.of("langfuse.observation.input", jsonMapper.writeValueAsString(prompt)));

        if (chat.getResponse() != null) {
            describeCompletion(chat);
        }
    }

    private void describeCompletion(ChatModelObservationContext chat) {
        List<String> completion = chat.getResponse()
                .getResults()
                .stream()
                .map(Generation::getOutput)
                .map(this::contentOf)
                .toList();

        chat.addHighCardinalityKeyValue(KeyValue.of("langfuse.observation.output", jsonMapper.writeValueAsString(String.join("\n", completion))));
    }

    private void describeTool(ToolCallingObservationContext tool) {
        typed(tool, "tool");
        tool.setContextualName(tool.getToolDefinition().name());
        tool.addHighCardinalityKeyValue(KeyValue.of("langfuse.observation.input", tool.getToolCallArguments()));

        if (tool.getToolCallResult() != null) {
            tool.addHighCardinalityKeyValue(KeyValue.of("langfuse.observation.output", tool.getToolCallResult()));
        }
    }

    private void describeRetrieval(VectorStoreObservationContext search, LegalReferences legalReferences) {
        List<Map<String, Object>> passages = search.getQueryResponse()
                .stream()
                .map(document -> passageOf(document, legalReferences))
                .toList();

        typed(search, "retriever");
        search.setContextualName("buscar-trechos");
        search.addHighCardinalityKeyValue(KeyValue.of("langfuse.observation.input", jsonMapper.writeValueAsString(search.getQueryRequest().getQuery())));
        search.addHighCardinalityKeyValue(KeyValue.of("langfuse.observation.output", jsonMapper.writeValueAsString(passages)));
    }

    private Optional<LlmCall> currentCall(ChatModelObservationContext chat) {
        ObservationView parent = chat.getParentObservation();

        while (parent != null && !(parent.getContextView() instanceof ChatClientObservationContext)) {
            parent = parent.getContextView().getParentObservation();
        }

        if (parent == null) {
            return Optional.empty();
        }

        ChatClientObservationContext client = (ChatClientObservationContext) parent.getContextView();

        return Optional.ofNullable((LlmCall) client.getRequest().context().get(LlmCall.PARAM));
    }

    private Map<String, Object> passageOf(Document document, LegalReferences legalReferences) {
        return Map.of(
                "source", legalReferences.documentName(document) + "|" + legalReferences.article(document),
                "score", document.getScore(),
                "text", document.getText()
        );
    }

    private Map<String, String> messageOf(Message message) {
        return Map.of(
                "role", message.getMessageType().getValue(),
                "content", contentOf(message)
        );
    }

    private String contentOf(Message message) {
        if (message instanceof ToolResponseMessage toolResponse) {
            return toolResponse.getResponses()
                    .stream()
                    .map(response -> response.name() + ": " + response.responseData())
                    .collect(Collectors.joining("\n\n"));
        }

        String text = Objects.requireNonNullElse(message.getText(), "");

        if (message instanceof AssistantMessage answer && answer.hasToolCalls()) {
            return text + answer.getToolCalls()
                    .stream()
                    .map(toolCall -> toolCall.name() + toolCall.arguments())
                    .collect(Collectors.joining("\n"));
        }

        return text;
    }

    private void typed(Observation.Context context, String type) {
        context.addHighCardinalityKeyValue(KeyValue.of("langfuse.observation.type", type));
    }

}

package com.chatbot.licita.domains.assistant;

import com.chatbot.licita.configs.ai.AssistantConfig;
import com.chatbot.licita.configs.ai.model.LlmCallClients;
import com.chatbot.licita.configs.langfuse.LlmCall;
import com.chatbot.licita.domains.assistant.tools.AssistantTool;
import com.chatbot.licita.domains.bidding.BiddingEntity;
import com.chatbot.licita.domains.chat.ChatRequestContext;
import com.chatbot.licita.domains.uploadedfile.BiddingFiles;
import com.chatbot.licita.domains.uploadedfile.UploadedFileEntity;
import com.chatbot.licita.domains.uploadedfile.UploadedFileType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.model.tool.autoconfigure.ToolCallingAutoConfiguration;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import reactor.core.publisher.Flux;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@SpringJUnitConfig
@TestPropertySource(properties = {"ai.assistant.max-tool-rounds=6", "spring.ai.tools.throw-exception-on-error=true"})
class AssistantTest {

    private static final UUID CHAT = UUID.randomUUID();

    @Autowired
    private Assistant assistant;

    @Autowired
    private ChatMemory chatMemory;

    @Autowired
    private ScriptedModel model;

    @Autowired
    private WeatherTool weatherTool;

    @BeforeEach
    void startOver() {
        model.reset();
        chatMemory.clear(CHAT.toString());
        weatherTool.failing = false;
    }

    @Test
    void consultsTheToolsTheModelAsksForAndAnswers() {
        model.callsTool().answers("Vai chover.");

        assertThat(ask("Vai chover hoje?")).isEqualTo("Vai chover.");
        assertThat(messagesOf(1)).extracting(Message::getMessageType)
                .containsExactly(MessageType.SYSTEM, MessageType.USER, MessageType.ASSISTANT, MessageType.TOOL);
    }

    @Test
    void remembersOnlyTheQuestionAndTheAnswer() {
        model.callsTool().answers("Vai chover.");

        ask("Vai chover hoje?");

        assertThat(chatMemory.get(CHAT.toString())).extracting(Message::getText).containsExactly("Vai chover hoje?", "Vai chover.");
    }

    @Test
    void answersWithoutToolsAfterTheLastRound() {
        for (int round = 0; round < 6; round++) {
            model.callsTool();
        }
        model.answers("Com o que consultei, vai chover.");

        assertThat(ask("Vai chover hoje?")).isEqualTo("Com o que consultei, vai chover.");
        assertThat(model.received).hasSize(7);
        assertThat(toolsOf(5)).isEqualTo(1);
        assertThat(toolsOf(6)).isZero();
        assertThat(messagesOf(6)).last().extracting(Message::getText).asString().startsWith("Você já fez todas as consultas permitidas");
        assertThat(chatMemory.get(CHAT.toString())).hasSize(2);
    }

    @Test
    void failsWhenAToolFails() {
        weatherTool.failing = true;
        model.callsTool().answers("Vai chover.");

        assertThatThrownBy(() -> ask("Vai chover hoje?")).hasStackTraceContaining("Previsão fora do ar");
    }

    @Test
    void tellsTheModelTheSituationOfTheChat() {
        BiddingEntity linhares = biddingOf("5", "SAAE de Linhares", "Software de atendimento");
        BiddingEntity security = biddingOf("7", "INSS", "Vigilância");
        security.setPncpNumber("29979036000140-1-000007/2026");
        UploadedFileEntity notice = fileOf("edital.pdf", UploadedFileType.NOTICE, linhares);
        ChatRequestContext chatRequest = chatRequestOf("");
        chatRequest.setAvailableBiddings(List.of(BiddingFiles.of(List.of(notice))));
        model.answers("Recebi o edital.");

        assistant.answer(chatRequest, List.of(notice), List.of(security)).blockLast();

        String instructions = messagesOf(0).get(0).getText().replace(System.lineSeparator(), "\n");
        assertThat(instructions).contains("""
                Data de hoje: 24/12/2026

                Certames da conversa:
                1. Certame 5/2026 - SAAE de Linhares - Software de atendimento

                Arquivos enviados nesta mensagem:
                - edital.pdf (edital), do certame 1

                Certames tratados na última resposta:
                - Certame 7/2026 - INSS - Vigilância, PNCP 29979036000140-1-000007/2026
                """);
        assertThat(instructions.strip()).endsWith("\"Não posso atender a esse pedido. Posso ajudar com editais, custos, resultados e dúvidas sobre licitações.\"");
        assertThat(messagesOf(0).get(1).getText()).isEqualTo("Enviei: edital.pdf");
    }

    private String ask(String question) {
        return String.join("", assistant.answer(chatRequestOf(question), List.of(), List.of())
                .collectList()
                .block());
    }

    private ChatRequestContext chatRequestOf(String question) {
        ChatRequestContext chatRequest = new ChatRequestContext(question);
        chatRequest.setChatId(CHAT);

        return chatRequest;
    }

    private List<Message> messagesOf(int call) {
        return model.received.get(call).getInstructions();
    }

    private int toolsOf(int call) {
        return ((ToolCallingChatOptions) model.received.get(call).getOptions()).getToolCallbacks().size();
    }

    private BiddingEntity biddingOf(String number, String agency, String object) {
        BiddingEntity bidding = new BiddingEntity();
        bidding.setId(UUID.randomUUID());
        bidding.setAgencyName(agency);
        bidding.setNumber(number);
        bidding.setYear(2026);
        bidding.setObject(object);

        return bidding;
    }

    private UploadedFileEntity fileOf(String name, UploadedFileType type, BiddingEntity bidding) {
        UploadedFileEntity file = new UploadedFileEntity();
        file.setId(UUID.randomUUID());
        file.setName(name);
        file.setType(type);
        file.setBidding(bidding);

        return file;
    }

    static class WeatherTool implements AssistantTool {

        private boolean failing;

        @Tool(description = "Previsão do tempo")
        public String forecast(ToolContext toolContext) {
            if (failing) {
                throw new IllegalStateException("Previsão fora do ar");
            }

            ChatRequestContext.of(toolContext).showProgress("Consultando a previsão");

            return "Chuva";
        }

    }

    static class ScriptedModel implements ChatModel {

        private final Deque<AssistantMessage> script = new ArrayDeque<>();
        private final List<Prompt> received = new ArrayList<>();

        ScriptedModel callsTool() {
            script.add(AssistantMessage.builder()
                    .content("")
                    .toolCalls(List.of(new AssistantMessage.ToolCall(UUID.randomUUID().toString(), "function", "forecast", "{}")))
                    .build());

            return this;
        }

        void answers(String text) {
            script.add(new AssistantMessage(text));
        }

        void reset() {
            script.clear();
            received.clear();
        }

        @Override
        public ChatResponse call(Prompt prompt) {
            received.add(prompt);

            return new ChatResponse(List.of(new Generation(script.remove())));
        }

        @Override
        public Flux<ChatResponse> stream(Prompt prompt) {
            return Flux.defer(() -> Flux.just(call(prompt)));
        }

        @Override
        public ChatOptions getOptions() {
            return ToolCallingChatOptions.builder().build();
        }

    }

    @TestConfiguration
    @ImportAutoConfiguration(ToolCallingAutoConfiguration.class)
    @Import({AssistantConfig.class, Assistant.class, ChatBriefing.class})
    static class Chat {

        @Bean
        ScriptedModel scriptedModel() {
            return new ScriptedModel();
        }

        @Bean
        WeatherTool weatherTool() {
            return new WeatherTool();
        }

        @Bean
        ChatMemory chatMemory() {
            return MessageWindowChatMemory.builder().build();
        }

        @Bean
        LlmCallClients llmCallClients(ScriptedModel model) {
            LlmCallClients clients = mock(LlmCallClients.class);
            when(clients.builderFor(LlmCall.CONDUCT_CHAT)).thenReturn(ChatClient.builder(model));

            return clients;
        }

        @Bean
        Clock clock() {
            return Clock.fixed(Instant.parse("2026-12-24T12:00:00Z"), ZoneId.of("America/Sao_Paulo"));
        }

    }

}

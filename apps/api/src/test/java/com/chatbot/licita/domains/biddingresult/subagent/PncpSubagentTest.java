package com.chatbot.licita.domains.biddingresult.subagent;

import com.chatbot.licita.configs.ai.PncpSubagentConfig;
import com.chatbot.licita.configs.ai.model.LlmCallClients;
import com.chatbot.licita.configs.langfuse.LlmCall;
import com.chatbot.licita.domains.biddingresult.BiddingOutcome;
import com.chatbot.licita.domains.biddingresult.BiddingOutcomeDescription;
import com.chatbot.licita.domains.biddingresult.BiddingResultService;
import com.chatbot.licita.domains.biddingresult.OutcomeStatus;
import com.chatbot.licita.domains.biddingresult.pncp.FoundAgencies;
import com.chatbot.licita.domains.biddingresult.pncp.PncpAgencyFinder;
import com.chatbot.licita.domains.biddingresult.pncp.PncpPurchaseSearch;
import io.micrometer.observation.ObservationRegistry;
import com.chatbot.licita.domains.chat.ChatRequestContext;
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
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.model.tool.autoconfigure.ToolCallingAutoConfiguration;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringJUnitConfig
@TestPropertySource(properties = {"ai.pncp-subagent.max-tool-calls=3", "spring.ai.tools.throw-exception-on-error=true"})
class PncpSubagentTest {

    private static final UUID CHAT = UUID.randomUUID();
    private static final String REQUEST = "Resultado do Pregão Eletrônico 7/2025 da prefeitura de Viana, ES";
    private static final String VIANA = "27165547000101-1-000003/2025";
    private static final String NOT_FOUND = "Certame: PNCP " + VIANA + "\n\n" + OutcomeStatus.NOT_FOUND.getDescription();

    @Autowired
    private PncpSubagent pncpSubagent;

    @Autowired
    private ChatMemory chatMemory;

    @Autowired
    private ScriptedModel model;

    @MockitoBean
    private PncpAgencyFinder pncpAgencyFinder;

    @MockitoBean
    private PncpPurchaseSearch pncpPurchaseSearch;

    @MockitoBean
    private BiddingResultService biddingResultService;

    @BeforeEach
    void startOver() {
        model.reset();
        chatMemory.clear("pncp-" + CHAT);
        when(pncpAgencyFinder.find(any())).thenReturn(new FoundAgencies(List.of(), List.of(), false));
        when(pncpPurchaseSearch.find(anyString(), anyString(), anyString(), anyInt())).thenReturn(List.of());
        when(biddingResultService.outcomeOf(anyString())).thenReturn(BiddingOutcome.without(OutcomeStatus.NOT_FOUND));
    }

    @Test
    void searchesAndDeliversWhatTheCodeRead() {
        model.calls(searchAgencies()).calls(searchBiddings()).calls(deliver(VIANA));

        assertThat(pncpSubagent.consult(chatRequest(CHAT), REQUEST)).isEqualTo(NOT_FOUND);
        assertThat(model.received).hasSize(3);
        assertThat(messagesOf(2)).extracting(Message::getMessageType).containsExactly(MessageType.SYSTEM, MessageType.USER,
                MessageType.ASSISTANT, MessageType.TOOL, MessageType.ASSISTANT, MessageType.TOOL);
    }

    @Test
    void knowsItsToolsAndTheDate() {
        model.calls(ask("Qual é o ano?"));

        pncpSubagent.consult(chatRequest(CHAT), REQUEST);

        assertThat(messagesOf(0).get(0).getText().strip()).startsWith("Você é o especialista em consultas ao PNCP").endsWith("Data de hoje: 24/12/2026");
        assertThat(((ToolCallingChatOptions) model.received.get(0).getOptions()).getToolCallbacks())
                .extracting(tool -> tool.getToolDefinition().name())
                .containsExactlyInAnyOrder("searchAgencies", "searchBiddings", "deliverBidding", "askForInformation");
    }

    @Test
    void remembersThePreviousRequestsOfTheChat() {
        model.calls(ask("Qual é o ano?")).calls(deliver(VIANA));

        pncpSubagent.consult(chatRequest(CHAT), "Resultado do Pregão 7 da prefeitura de Viana");
        pncpSubagent.consult(chatRequest(CHAT), "O ano é 2025");

        assertThat(messagesOf(1)).extracting(Message::getText).endsWith(
                "Resultado do Pregão 7 da prefeitura de Viana", "O certame ainda não foi entregue: Qual é o ano?", "O ano é 2025");
        assertThat(chatMemory.get("pncp-" + CHAT)).hasSize(4);
        assertThat(chatMemory.get(CHAT.toString())).isEmpty();
    }

    @Test
    void doesNotRememberTheRequestsOfAnotherChat() {
        model.calls(ask("Qual é o ano?")).calls(ask("Qual é o órgão?"));

        pncpSubagent.consult(chatRequest(CHAT), REQUEST);
        pncpSubagent.consult(chatRequest(UUID.randomUUID()), "Resultado do Pregão 9/2025");

        assertThat(messagesOf(1)).hasSize(2);
    }

    @Test
    void deliversEveryBiddingAskedAtOnce() {
        String other = "27165547000101-1-000009/2025";
        model.calls(deliver(VIANA), deliver(other));

        assertThat(pncpSubagent.consult(chatRequest(CHAT), REQUEST)).contains(NOT_FOUND, "Certame: PNCP " + other);
    }

    @Test
    void doesNotPassOnATextWrittenByTheModel() {
        model.answers("A vencedora foi a Empresa Inventada, por R$ 10,00.");

        assertThat(pncpSubagent.consult(chatRequest(CHAT), REQUEST))
                .startsWith("O certame ainda não foi entregue: a consulta terminou sem resposta.")
                .doesNotContain("Inventada");
    }

    @Test
    void stopsAfterTheLastToolCallAllowed() {
        model.calls(searchAgencies()).calls(searchAgencies()).calls(searchAgencies()).calls(deliver(VIANA));

        assertThat(pncpSubagent.consult(chatRequest(CHAT), REQUEST)).startsWith("O certame ainda não foi entregue: a consulta terminou sem resposta.");
        verify(pncpAgencyFinder, times(3)).find(any());
        verify(biddingResultService, never()).outcomeOf(anyString());
    }

    @Test
    void warnsWhenTheModelFailsAndAnswersTheNextRequest() {
        model.fails();
        model.calls(deliver(VIANA));

        assertThat(pncpSubagent.consult(chatRequest(CHAT), REQUEST)).startsWith("A consulta não foi concluída por uma falha do nosso lado");
        assertThat(pncpSubagent.consult(chatRequest(CHAT), REQUEST)).isEqualTo(NOT_FOUND);
    }

    @Test
    void warnsWhenAToolFails() {
        when(biddingResultService.outcomeOf(anyString())).thenThrow(new IllegalStateException("banco fora do ar"));
        model.calls(deliver(VIANA));

        assertThat(pncpSubagent.consult(chatRequest(CHAT), REQUEST))
                .startsWith("A consulta não foi concluída por uma falha do nosso lado")
                .doesNotContain("banco fora do ar");
    }

    private ChatRequestContext chatRequest(UUID chatId) {
        ChatRequestContext chatRequest = new ChatRequestContext(REQUEST);
        chatRequest.setChatId(chatId);

        return chatRequest;
    }

    private List<Message> messagesOf(int call) {
        return model.received.get(call).getInstructions();
    }

    private AssistantMessage.ToolCall searchAgencies() {
        return toolCall("searchAgencies", "{\"name\": \"Município de Viana\", \"state\": \"ES\"}");
    }

    private AssistantMessage.ToolCall searchBiddings() {
        return toolCall("searchBiddings", "{\"cnpj\": \"27165547000101\", \"modality\": \"Pregão Eletrônico\", \"number\": \"7\", \"year\": 2025}");
    }

    private AssistantMessage.ToolCall deliver(String pncpNumber) {
        return toolCall("deliverBidding", "{\"pncpNumber\": \"" + pncpNumber + "\"}");
    }

    private AssistantMessage.ToolCall ask(String message) {
        return toolCall("askForInformation", "{\"message\": \"" + message + "\"}");
    }

    private AssistantMessage.ToolCall toolCall(String name, String arguments) {
        return new AssistantMessage.ToolCall(UUID.randomUUID().toString(), "function", name, arguments);
    }

    static class ScriptedModel implements ChatModel {

        private static final AssistantMessage FAILURE = new AssistantMessage("");

        private final Deque<AssistantMessage> script = new ArrayDeque<>();
        private final List<Prompt> received = new ArrayList<>();

        ScriptedModel calls(AssistantMessage.ToolCall... toolCalls) {
            script.add(AssistantMessage.builder()
                    .content("")
                    .toolCalls(Arrays.asList(toolCalls))
                    .build());

            return this;
        }

        void answers(String text) {
            script.add(new AssistantMessage(text));
        }

        void fails() {
            script.add(FAILURE);
        }

        void reset() {
            script.clear();
            received.clear();
        }

        @Override
        public ChatResponse call(Prompt prompt) {
            received.add(prompt);

            AssistantMessage message = script.remove();

            if (message == FAILURE) {
                throw new IllegalStateException("Failed to generate content");
            }

            return new ChatResponse(List.of(new Generation(message)));
        }

        @Override
        public ChatOptions getOptions() {
            return ToolCallingChatOptions.builder().build();
        }

    }

    @TestConfiguration
    @ImportAutoConfiguration(ToolCallingAutoConfiguration.class)
    @Import({PncpSubagentConfig.class, PncpSubagent.class, PncpSubagentTools.class, PncpSubagentDescription.class, BiddingOutcomeDescription.class})
    static class Subagent {

        @Bean
        ScriptedModel scriptedModel() {
            return new ScriptedModel();
        }

        @Bean
        ChatMemory chatMemory() {
            return MessageWindowChatMemory.builder().build();
        }

        @Bean
        ObservationRegistry observationRegistry() {
            return ObservationRegistry.NOOP;
        }

        @Bean
        LlmCallClients llmCallClients(ScriptedModel model) {
            LlmCallClients clients = mock(LlmCallClients.class);
            when(clients.builderFor(LlmCall.CONSULT_PNCP)).thenReturn(ChatClient.builder(model));

            return clients;
        }

        @Bean
        Clock clock() {
            return Clock.fixed(Instant.parse("2026-12-24T12:00:00Z"), ZoneId.of("America/Sao_Paulo"));
        }

    }

}

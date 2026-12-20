package com.chatbot.bula.domains.message;

import com.chatbot.bula.configs.ai.FileExcerptProperties;
import com.chatbot.bula.domains.bidding.BiddingService;
import com.chatbot.bula.domains.chat.ChatRepository;
import com.chatbot.bula.domains.chat.ChatRequestObservation;
import com.chatbot.bula.domains.chat.ChatService;
import com.chatbot.bula.domains.message.dtos.FirstMessageResult;
import com.chatbot.bula.domains.message.dtos.MessageFileResponse;
import com.chatbot.bula.domains.message.dtos.MessageHistoryResponse;
import com.chatbot.bula.domains.message.dtos.MessageRequest;
import com.chatbot.bula.domains.message.dtos.MessageResponse;
import com.chatbot.bula.domains.uploadedfile.PdfReader;
import com.chatbot.bula.domains.uploadedfile.TestPdf;
import com.chatbot.bula.domains.uploadedfile.UploadedFileService;
import com.chatbot.bula.domains.uploadedfile.identification.FileIdentifier;
import com.chatbot.bula.evals.EvalDatabase;
import com.chatbot.bula.mappers.BiddingMapperImpl;
import com.chatbot.bula.mappers.ChatMapperImpl;
import com.chatbot.bula.mappers.MessageMapperImpl;
import com.chatbot.bula.mappers.UploadedFileMapperImpl;
import com.chatbot.bula.rag.CitationParser;
import com.chatbot.bula.rag.LegalReferences;
import io.micrometer.observation.ObservationRegistry;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.Test;
import org.mockito.Answers;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Pageable;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import reactor.core.publisher.Flux;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@DataJpaTest
@EnableConfigurationProperties(FileExcerptProperties.class)
@Testcontainers
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({
        MessageService.class, MessageMapperImpl.class,
        ChatService.class, ChatMapperImpl.class, ChatRequestObservation.class,
        UploadedFileService.class, UploadedFileMapperImpl.class, BiddingMapperImpl.class, PdfReader.class,
        LegalReferences.class, CitationParser.class
})
class MessageServiceTest {

    @Container
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(EvalDatabase.PGVECTOR);

    @Autowired
    private MessageService messageService;

    @Autowired
    private UploadedFileService uploadedFileService;

    @Autowired
    private ChatService chatService;

    @Autowired
    private ChatRepository chatRepository;

    @Autowired
    private EntityManager entityManager;

    @MockitoBean(name = "chatClient", answers = Answers.RETURNS_DEEP_STUBS)
    private ChatClient chatClient;

    @MockitoBean(name = "fileChatClient", answers = Answers.RETURNS_DEEP_STUBS)
    private ChatClient fileChatClient;

    @MockitoBean(name = "titleChatClient", answers = Answers.RETURNS_DEEP_STUBS)
    private ChatClient titleChatClient;

    @MockitoBean
    private FileIdentifier fileIdentifier;

    @MockitoBean
    private BiddingService biddingService;

    @DynamicPropertySource
    static void connection(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Test
    void returnsFilesOfMessageInHistory() throws IOException {
        when(titleChatClient.prompt().user(anyString()).call().content()).thenReturn("Habilitação");
        UUID notice = upload("edital.pdf", "Edital");
        UUID terms = upload("termo.pdf", "Termo de Referência");

        FirstMessageResult result = messageService.sendFirstMessage(new MessageRequest("Analise", Set.of(terms, notice)));

        MessageHistoryResponse message = historyOf(result.chatId()).get(0);
        assertThat(message.content()).isEqualTo("Analise");
        assertThat(message.files()).containsExactly(
                new MessageFileResponse(notice, "edital.pdf"),
                new MessageFileResponse(terms, "termo.pdf")
        );
    }

    @Test
    void answersAndNamesChatFromFileContent() throws IOException {
        UUID notice = upload("edital.pdf", "Contratação de suporte técnico");
        when(titleChatClient.prompt().user("Arquivo: edital.pdf\nContratação de suporte técnico").call().content())
                .thenReturn("Suporte técnico");
        answerAboutFiles("Este é um edital de suporte técnico.");

        FirstMessageResult result = messageService.sendFirstMessage(new MessageRequest(null, Set.of(notice)));
        List<MessageResponse> stream = result.stream().collectList().block();

        assertThat(stream).containsExactly(
                new MessageResponse("Este é um edital de suporte técnico.", List.of(), false),
                new MessageResponse("", List.of(), true)
        );
        assertThat(chatService.get(result.chatId()).title()).isEqualTo("Suporte técnico");
        assertThat(historyOf(result.chatId())).extracting(MessageHistoryResponse::content)
                .containsExactly("", "Este é um edital de suporte técnico.");
        verifyNoInteractions(chatClient);
    }

    @Test
    void rejectsUnknownFileWithoutCreatingChat() {
        MessageRequest request = new MessageRequest("Analise", Set.of(UUID.randomUUID()));

        assertThatThrownBy(() -> messageService.sendFirstMessage(request)).isInstanceOf(EntityNotFoundException.class);
        assertThat(chatRepository.count()).isZero();
    }

    private void answerAboutFiles(String answer) {
        ChatClientResponse response = new ChatClientResponse(
                new ChatResponse(List.of(new Generation(new AssistantMessage(answer)))), Map.of());

        when(fileChatClient.prompt().system(any(Consumer.class)).user(any(Consumer.class)).advisors(any(Consumer.class)).stream().chatClientResponse())
                .thenReturn(Flux.just(response));
    }

    private UUID upload(String name, String text) throws IOException {
        return uploadedFileService.upload(name, TestPdf.withPages(text)).id();
    }

    private List<MessageHistoryResponse> historyOf(UUID chatId) {
        entityManager.flush();
        entityManager.clear();

        return messageService.getHistoryByChat(chatId, Pageable.unpaged()).getContent();
    }

    @TestConfiguration
    static class Observations {

        @Bean
        ObservationRegistry observationRegistry() {
            return ObservationRegistry.NOOP;
        }

    }

}

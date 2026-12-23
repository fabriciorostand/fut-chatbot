package com.chatbot.bula.domains.message;

import com.chatbot.bula.configs.ai.FileExcerptProperties;
import com.chatbot.bula.domains.bidding.BiddingEntity;
import com.chatbot.bula.domains.bidding.BiddingService;
import com.chatbot.bula.domains.bidding.similar.SimilarBiddingDescription;
import com.chatbot.bula.domains.bidding.similar.SimilarBiddingFinder;
import com.chatbot.bula.domains.bidding.similar.SoughtSubjectReader;
import com.chatbot.bula.domains.biddingresult.AskedBidding;
import com.chatbot.bula.domains.biddingresult.AskedBiddingReader;
import com.chatbot.bula.domains.biddingresult.BiddingOutcome;
import com.chatbot.bula.domains.biddingresult.BiddingOutcomeDescription;
import com.chatbot.bula.domains.biddingresult.BiddingResultEntity;
import com.chatbot.bula.domains.biddingresult.BiddingResultService;
import com.chatbot.bula.domains.biddingresult.OutcomeStatus;
import com.chatbot.bula.domains.challenge.ChallengeDeadline;
import com.chatbot.bula.domains.challenge.ChallengeMaterial;
import com.chatbot.bula.domains.challenge.ChallengePreparer;
import com.chatbot.bula.domains.challenge.ChallengeType;
import com.chatbot.bula.domains.chat.AnswerSources;
import com.chatbot.bula.domains.chat.ChatRepository;
import com.chatbot.bula.domains.chat.ChatRequestObservation;
import com.chatbot.bula.domains.chat.ChatService;
import com.chatbot.bula.domains.clause.ClauseEntity;
import com.chatbot.bula.domains.clause.ClauseService;
import com.chatbot.bula.domains.clause.ClauseTopic;
import com.chatbot.bula.domains.clause.RiskLevel;
import com.chatbot.bula.domains.company.CompanyProfileService;
import com.chatbot.bula.domains.compliance.ComplianceService;
import com.chatbot.bula.domains.compliance.ComplianceSituation;
import com.chatbot.bula.domains.compliance.ReadComparisons;
import com.chatbot.bula.domains.compliance.ReferenceDates;
import com.chatbot.bula.domains.compliance.RequirementComparer;
import com.chatbot.bula.domains.collectiveagreement.CollectiveAgreementService;
import com.chatbot.bula.domains.costsheet.BidCalculator;
import com.chatbot.bula.domains.costsheet.CostSheetDescription;
import com.chatbot.bula.domains.costsheet.CostSheetReader;
import com.chatbot.bula.domains.costsheet.CostSheetService;
import com.chatbot.bula.domains.inconsistency.InconsistencyEntity;
import com.chatbot.bula.domains.inconsistency.InconsistencyService;
import com.chatbot.bula.domains.message.bidding.BiddingAnswers;
import com.chatbot.bula.domains.message.bidding.BiddingChooser;
import com.chatbot.bula.domains.message.bidding.BiddingMentions;
import com.chatbot.bula.domains.uploadedfile.BiddingFiles;
import org.springframework.jdbc.core.JdbcTemplate;
import com.chatbot.bula.domains.message.classification.ClassifiedRequest;
import com.chatbot.bula.domains.message.classification.ClassifiedRequests;
import com.chatbot.bula.domains.message.classification.RequestCategory;
import com.chatbot.bula.domains.message.classification.RequestClassifier;
import com.chatbot.bula.domains.message.dtos.FirstMessageResult;
import com.chatbot.bula.domains.message.dtos.MessageFileResponse;
import com.chatbot.bula.domains.message.dtos.MessageHistoryResponse;
import com.chatbot.bula.domains.message.dtos.MessageRequest;
import com.chatbot.bula.domains.message.dtos.MessageResponse;
import com.chatbot.bula.domains.requirement.ProofMoment;
import com.chatbot.bula.domains.requirement.ReadRequirements;
import com.chatbot.bula.domains.requirement.RequirementCategory;
import com.chatbot.bula.domains.requirement.RequirementReader;
import com.chatbot.bula.domains.requirement.RequirementService;
import com.chatbot.bula.domains.uploadedfile.PdfReader;
import com.chatbot.bula.domains.uploadedfile.SignatureDate;
import com.chatbot.bula.domains.uploadedfile.TestPdf;
import com.chatbot.bula.domains.uploadedfile.UploadedFileEntity;
import com.chatbot.bula.domains.uploadedfile.UploadedFileService;
import com.chatbot.bula.domains.uploadedfile.UploadedFileType;
import com.chatbot.bula.domains.uploadedfile.chunk.FileChunkIndex;
import com.chatbot.bula.domains.uploadedfile.chunk.PageCitations;
import com.chatbot.bula.domains.uploadedfile.chunk.PageReference;
import com.chatbot.bula.domains.uploadedfile.identification.FileIdentifier;
import com.chatbot.bula.domains.uploadedfile.identification.IdentificationModel;
import com.chatbot.bula.domains.uploadedfile.identification.TermsMatcher;
import com.chatbot.bula.evals.EvalDatabase;
import com.chatbot.bula.mappers.BiddingMapperImpl;
import com.chatbot.bula.mappers.ChatMapperImpl;
import com.chatbot.bula.mappers.MessageMapperImpl;
import com.chatbot.bula.mappers.UploadedFileMapperImpl;
import com.chatbot.bula.rag.CitationParser;
import com.chatbot.bula.rag.LegalReferences;
import com.chatbot.bula.rag.SourceFormatter;
import io.micrometer.observation.ObservationRegistry;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Answers;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.document.Document;
import org.springframework.ai.rag.advisor.RetrievalAugmentationAdvisor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.domain.Pageable;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import reactor.core.publisher.Flux;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@DataJpaTest
@EnableConfigurationProperties(FileExcerptProperties.class)
@Testcontainers
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({
        MessageService.class, MessageMapperImpl.class,
        ChatService.class, ChatMapperImpl.class, ChatRequestObservation.class,
        UploadedFileService.class, UploadedFileMapperImpl.class, BiddingMapperImpl.class, CostSheetReader.class, CostSheetService.class, BidCalculator.class, CostSheetDescription.class,
        CollectiveAgreementService.class,
        PdfReader.class, SignatureDate.class,
        AnswerSources.class, LegalReferences.class, CitationParser.class, PageCitations.class,
        FileQuestionAnswerer.class, AnswerStream.class, BiddingChooser.class,
        CompanyQuestionAnswerer.class, CompanyProfileService.class, CostAnswerer.class,
        BiddingAnswers.class, RequirementAnswerer.class, RequirementService.class,
        ComplianceAnswerer.class, ComplianceService.class, ReferenceDates.class, TeamAnswerer.class, ClauseAnswerer.class,
        InconsistencyAnswerer.class, ChallengeAnswerer.class, RecommendationAnswerer.class,
        ResultAnswerer.class, BiddingOutcomeDescription.class, SimilarBiddingAnswerer.class, SimilarBiddingDescription.class,
        AnswerMemory.class, SourceFormatter.class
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

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoBean(name = "chatClient", answers = Answers.RETURNS_DEEP_STUBS)
    private ChatClient chatClient;

    @MockitoBean(name = "fileChatClient", answers = Answers.RETURNS_DEEP_STUBS)
    private ChatClient fileChatClient;

    @MockitoBean(name = "fileQuestionChatClient", answers = Answers.RETURNS_DEEP_STUBS)
    private ChatClient fileQuestionChatClient;

    @MockitoBean(name = "titleChatClient", answers = Answers.RETURNS_DEEP_STUBS)
    private ChatClient titleChatClient;

    @MockitoBean
    private FileIdentifier fileIdentifier;

    @MockitoBean
    private BiddingService biddingService;

    @MockitoBean
    private TermsMatcher termsMatcher;

    @MockitoBean
    private RequestClassifier requestClassifier;

    @MockitoBean
    private FileChunkIndex fileChunkIndex;

    @MockitoBean
    private BiddingMentions biddingMentions;

    @MockitoBean(name = "companyQuestionChatClient", answers = Answers.RETURNS_DEEP_STUBS)
    private ChatClient companyQuestionChatClient;

    @MockitoBean(name = "costsChatClient", answers = Answers.RETURNS_DEEP_STUBS)
    private ChatClient costsChatClient;

    @MockitoBean(name = "recommendationChatClient", answers = Answers.RETURNS_DEEP_STUBS)
    private ChatClient recommendationChatClient;

    @MockitoBean(name = "resultsChatClient", answers = Answers.RETURNS_DEEP_STUBS)
    private ChatClient resultsChatClient;

    @MockitoBean
    private BiddingResultService biddingResultService;

    @MockitoBean
    private AskedBiddingReader askedBiddingReader;

    @MockitoBean(name = "similarBiddingsChatClient", answers = Answers.RETURNS_DEEP_STUBS)
    private ChatClient similarBiddingsChatClient;

    @MockitoBean
    private SoughtSubjectReader soughtSubjectReader;

    @MockitoBean
    private SimilarBiddingFinder similarBiddingFinder;

    @MockitoBean
    private IdentificationModel identificationModel;

    @MockitoBean(name = "requirementsChatClient", answers = Answers.RETURNS_DEEP_STUBS)
    private ChatClient requirementsChatClient;

    @MockitoBean
    private RequirementReader requirementReader;

    @MockitoBean(name = "complianceChatClient", answers = Answers.RETURNS_DEEP_STUBS)
    private ChatClient complianceChatClient;

    @MockitoBean
    private RequirementComparer requirementComparer;

    @MockitoBean(name = "teamChatClient", answers = Answers.RETURNS_DEEP_STUBS)
    private ChatClient teamChatClient;

    @MockitoBean(name = "clausesChatClient", answers = Answers.RETURNS_DEEP_STUBS)
    private ChatClient clausesChatClient;

    @MockitoBean
    private ClauseService clauseService;

    @MockitoBean(name = "inconsistenciesChatClient", answers = Answers.RETURNS_DEEP_STUBS)
    private ChatClient inconsistenciesChatClient;

    @MockitoBean
    private InconsistencyService inconsistencyService;

    @MockitoBean(name = "challengeDraftingChatClient", answers = Answers.RETURNS_DEEP_STUBS)
    private ChatClient challengeDraftingChatClient;

    @MockitoBean
    private ChallengePreparer challengePreparer;

    @MockitoBean
    private ChatMemory chatMemory;

    @DynamicPropertySource
    static void connection(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @BeforeEach
    void classifiesAsLegalByDefault() {
        classifyAs(RequestCategory.LEGAL);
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
        answerAboutFiles("Este é um edital de suporte técnico.");
        when(titleChatClient.prompt().user("Arquivo: edital.pdf\nContratação de suporte técnico").call().content())
                .thenReturn("Suporte técnico");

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
    void linksTermsToNoticeSentInTheSameMessage() throws IOException {
        BiddingEntity bidding = biddingOf("5");
        UUID notice = upload("edital.pdf", "Edital 5", UploadedFileType.NOTICE, bidding);
        UUID terms = upload("termo.pdf", "Termo de referência", UploadedFileType.TERMS_OF_REFERENCE, null);
        when(termsMatcher.noticeOf(any(), any())).thenAnswer(call -> Optional.of(call.<List<?>>getArgument(1).get(0)));
        answerAboutFiles("Recebi o edital e o termo.");

        List<MessageResponse> stream = messageService.sendFirstMessage(new MessageRequest(null, Set.of(notice, terms))).stream()
                .collectList()
                .block();

        assertThat(stream).extracting(MessageResponse::content).containsExactly("Recebi o edital e o termo.", "");
        assertThat(biddingIdOf(terms)).isEqualTo(bidding.getId());
    }

    @Test
    void asksForTheNoticeWhenTermsHasNoneInTheChat() throws IOException {
        UUID terms = upload("termo.pdf", "Termo de referência", UploadedFileType.TERMS_OF_REFERENCE, null);
        answerAboutFiles("Recebi o termo.");

        FirstMessageResult result = messageService.sendFirstMessage(new MessageRequest(null, Set.of(terms)));
        List<MessageResponse> stream = result.stream().collectList().block();

        String warning = "\n\nNão encontrei nesta conversa o edital correspondente a: termo.pdf. Envie o edital para que eu possa relacioná-los.";
        assertThat(stream).extracting(MessageResponse::content).containsExactly("Recebi o termo.", warning, "");
        assertThat(historyOf(result.chatId())).extracting(MessageHistoryResponse::content)
                .containsExactly("", "Recebi o termo." + warning);
        assertThat(biddingIdOf(terms)).isNull();
        verifyNoInteractions(termsMatcher);
    }

    @Test
    void linksTermsSentBeforeTheNotice() throws IOException {
        BiddingEntity bidding = biddingOf("5");
        UUID terms = upload("termo.pdf", "Termo de referência", UploadedFileType.TERMS_OF_REFERENCE, null);
        UUID notice = upload("edital.pdf", "Edital 5", UploadedFileType.NOTICE, bidding);
        when(termsMatcher.noticeOf(any(), any())).thenAnswer(call -> Optional.of(call.<List<?>>getArgument(1).get(0)));
        answerAboutFiles("Recebi.");
        UUID chatId = messageService.sendFirstMessage(new MessageRequest(null, Set.of(terms))).chatId();

        messageService.sendMessage(chatId, new MessageRequest(null, Set.of(notice))).collectList().block();

        assertThat(biddingIdOf(terms)).isEqualTo(bidding.getId());
    }

    @Test
    void answersLegalQuestionFromKnowledgeBase() {
        answerQuestion("O prazo é de 3 dias úteis.");

        assertThat(contentsOf(messageService.sendFirstMessage(new MessageRequest("Qual o prazo para impugnar?", null))))
                .containsExactly("O prazo é de 3 dias úteis.", "");
    }

    @Test
    void listsBiddingsOfTheAskedSubject() {
        BiddingEntity security = biddingOf("7", "INSS");
        security.setObject("Vigilância armada");
        security.setEstimatedValue(new BigDecimal("1200000"));
        security.setPncpNumber("29979036000140-1-000007/2026");
        BiddingResultEntity result = resultOf("SEGURA LTDA", "980000");
        result.setBidding(security);
        entityManager.persist(result);
        BiddingEntity concierge = biddingOf("8", "Senado Federal");
        concierge.setObject("Vigilância desarmada");
        classifyAs(RequestCategory.SIMILAR_BIDDINGS);
        answerSimilarBiddings("Encontrei dois.", "vigilância");
        when(similarBiddingFinder.find("vigilância", List.of())).thenReturn(List.of(security, concierge));

        List<MessageResponse> stream = messageService.sendFirstMessage(new MessageRequest("Já tivemos algum de vigilância?", null)).stream()
                .collectList()
                .block();

        assertThat(stream).containsExactly(
                new MessageResponse("Encontrei dois.", List.of(), false),
                new MessageResponse("", List.of("PNCP 29979036000140-1-000007/2026"), true)
        );
        assertThat(similarBiddingsSent()).isEqualTo("""
                - Certame 7/2026 - INSS
                  Objeto: Vigilância armada
                  Valor estimado: R$ 1.200.000,00
                  Vencedores:
                  - SEGURA LTDA (CNPJ 03.063.803/0001-83): total R$ 980.000,00, itens 1, resultado de 10/08/2026
                - Certame 8/2026 - Senado Federal
                  Objeto: Vigilância desarmada
                  Valor estimado: não está na base
                  Vencedores: não estão na base""");
    }

    @Test
    void comparesWithTheOnlyBiddingFoundBefore() {
        BiddingEntity security = biddingOf("7", "INSS");
        security.setObject("Vigilância armada");
        FirstMessageResult first = findSecurityBiddings(List.of(security));
        answerSimilarBiddings("Nenhum parecido.", "");

        messageService.sendMessage(first.chatId(), new MessageRequest("Tem algum parecido com esse?", null))
                .collectList()
                .block();

        verify(similarBiddingFinder).find("Vigilância armada", List.of(security.getId()));
    }

    @Test
    void savesOnceTheBiddingOfTwoSubjects() throws IOException {
        BiddingEntity bidding = biddingOf("5");
        bidding.setObject("Software de atendimento");
        UUID notice = upload("edital.pdf", "Edital", UploadedFileType.NOTICE, bidding);
        classifyAs(RequestCategory.PAST_RESULTS, RequestCategory.SIMILAR_BIDDINGS);
        answerResults("Ainda não há vencedor.");
        when(biddingResultService.outcomeOf(any(BiddingEntity.class))).thenReturn(BiddingOutcome.without(OutcomeStatus.WITHOUT_WINNER));
        answerSimilarBiddings("Nenhum parecido.", "");

        FirstMessageResult result = messageService.sendFirstMessage(new MessageRequest("Quem ganhou e tem algum parecido?", Set.of(notice)));
        contentsOf(result);
        entityManager.flush();

        assertThat(historyOf(result.chatId())).extracting(MessageHistoryResponse::content)
                .containsExactly("Quem ganhou e tem algum parecido?", "Ainda não há vencedor.\n\nNenhum parecido.");
    }

    @Test
    void doesNotChooseAmongSeveralBiddingsFoundBefore() {
        FirstMessageResult first = findSecurityBiddings(List.of(biddingOf("7", "INSS"), biddingOf("8", "Senado Federal")));
        answerSimilarBiddings("Qual serviço interessa?", "");

        messageService.sendMessage(first.chatId(), new MessageRequest("Tem algum parecido com esse?", null))
                .collectList()
                .block();

        verify(similarBiddingFinder, times(1)).find(anyString(), anyList());
    }

    @Test
    void comparesWithTheObjectOfTheNoticeInTheChat() throws IOException {
        BiddingEntity bidding = biddingOf("5");
        bidding.setObject("Software de atendimento");
        UUID notice = upload("edital.pdf", "Edital", UploadedFileType.NOTICE, bidding);
        classifyAs(RequestCategory.SIMILAR_BIDDINGS);
        answerSimilarBiddings("Nenhum parecido.", "");

        contentsOf(messageService.sendFirstMessage(new MessageRequest("Tem algum parecido?", Set.of(notice))));

        verify(similarBiddingFinder).find("Software de atendimento", List.of(bidding.getId()));
        assertThat(similarBiddingsSent()).isEqualTo("Nenhum certame parecido foi encontrado na base.");
    }

    @Test
    void comparesWithTheBiddingOfThePreviousAnswerWhenThereAreNoFiles() {
        BiddingEntity bidding = biddingOf("5");
        bidding.setObject("Software de atendimento");
        bidding.setPncpNumber("27834977000160-1-000024/2026");
        BiddingResultEntity result = resultOf("MONITCALL", "46680");
        result.setBidding(bidding);
        classifyAs(RequestCategory.PAST_RESULTS);
        answerResults("A MONITCALL venceu.");
        AskedBidding asked = asksAbout("5/2026");
        when(biddingResultService.outcomeOf(asked)).thenReturn(BiddingOutcome.published(List.of(result)));
        FirstMessageResult first = messageService.sendFirstMessage(new MessageRequest("Quem ganhou o pregão 5/2026 do SAAE?", null));
        contentsOf(first);
        classifyAs(RequestCategory.SIMILAR_BIDDINGS);
        answerSimilarBiddings("Nenhum parecido.", "");

        messageService.sendMessage(first.chatId(), new MessageRequest("Tem algum parecido com esse?", null))
                .collectList()
                .block();

        verify(similarBiddingFinder).find("Software de atendimento", List.of(bidding.getId()));
    }

    @Test
    void asksWhatToSearchWithoutSubjectAndWithoutBidding() {
        classifyAs(RequestCategory.SIMILAR_BIDDINGS);
        answerSimilarBiddings("Qual serviço interessa?", "");

        assertThat(contentsOf(messageService.sendFirstMessage(new MessageRequest("Tem algum parecido?", null))))
                .containsExactly("Qual serviço interessa?", "");
        assertThat(similarBiddingsSent()).isEqualTo("A busca não foi feita, porque falta saber o que procurar.");
        verifyNoInteractions(similarBiddingFinder);
    }

    @Test
    void answersLegalPartAndSimilarBiddings() {
        classifyAs(RequestCategory.SIMILAR_BIDDINGS, RequestCategory.LEGAL);
        answerQuestion("O reajuste é anual.");
        answerSimilarBiddings("Nenhum parecido.", "limpeza");

        assertThat(contentsOf(messageService.sendFirstMessage(new MessageRequest("Tem algum de limpeza e o que é reajuste?", null))))
                .containsExactly("O reajuste é anual.", "\n\n", "Nenhum parecido.", "");
    }

    @Test
    void answersWhoWonFromThePortal() throws IOException {
        BiddingEntity bidding = biddingOf("5");
        bidding.setPncpNumber("27834977000160-1-000024/2026");
        UUID notice = upload("edital.pdf", "Edital", UploadedFileType.NOTICE, bidding);
        classifyAs(RequestCategory.PAST_RESULTS);
        answerResults("A MONITCALL venceu por R$ 46.680,00.");
        when(biddingResultService.outcomeOf(any(BiddingEntity.class))).thenReturn(BiddingOutcome.published(List.of(resultOf("MONITCALL", "46680"))));

        List<MessageResponse> stream = messageService.sendFirstMessage(new MessageRequest("Quem ganhou?", Set.of(notice))).stream()
                .collectList()
                .block();

        assertThat(stream).containsExactly(
                new MessageResponse("A MONITCALL venceu por R$ 46.680,00.", List.of(), false),
                new MessageResponse("", List.of("PNCP 27834977000160-1-000024/2026"), true)
        );
        assertThat(outcomeSent()).contains("- MONITCALL (CNPJ 03.063.803/0001-83): total R$ 46.680,00");
    }

    @Test
    void explainsWhenThereIsNoWinnerYet() throws IOException {
        UUID notice = upload("edital.pdf", "Edital", UploadedFileType.NOTICE, biddingOf("5"));
        classifyAs(RequestCategory.PAST_RESULTS);
        answerResults("Ainda não há vencedor.");
        when(biddingResultService.outcomeOf(any(BiddingEntity.class))).thenReturn(BiddingOutcome.without(OutcomeStatus.WITHOUT_WINNER));

        List<MessageResponse> stream = messageService.sendFirstMessage(new MessageRequest("Quem ganhou?", Set.of(notice))).stream()
                .collectList()
                .block();

        assertThat(stream).last().isEqualTo(new MessageResponse("", List.of(), true));
        assertThat(outcomeSent()).isEqualTo("O certame está no PNCP, mas ainda não há vencedor publicado.");
    }

    @Test
    void answersWhoWonABiddingWithoutFiles() {
        BiddingEntity bidding = biddingOf("5");
        bidding.setPncpNumber("27834977000160-1-000024/2026");
        classifyAs(RequestCategory.PAST_RESULTS);
        answerResults("A MONITCALL venceu.");
        AskedBidding asked = asksAbout("5/2026");
        BiddingResultEntity result = resultOf("MONITCALL", "46680");
        result.setBidding(bidding);
        when(biddingResultService.outcomeOf(asked)).thenReturn(BiddingOutcome.published(List.of(result)));

        FirstMessageResult answer = messageService.sendFirstMessage(new MessageRequest("Quem ganhou o pregão 5/2026 do SAAE?", null));

        assertThat(answer.stream().collectList().block()).last()
                .isEqualTo(new MessageResponse("", List.of("PNCP 27834977000160-1-000024/2026"), true));
    }

    @Test
    void consultsTheAskedBiddingWhenTheFileIsAboutAnother() throws IOException {
        UUID notice = upload("edital.pdf", "Edital", UploadedFileType.NOTICE, biddingOf("5"));
        classifyAs(RequestCategory.PAST_RESULTS);
        answerResults("Não encontrei esse certame.");
        AskedBidding asked = asksAbout("90001/2025");
        when(biddingResultService.outcomeOf(asked)).thenReturn(BiddingOutcome.without(OutcomeStatus.NOT_FOUND));

        contentsOf(messageService.sendFirstMessage(new MessageRequest("Quem ganhou o pregão 90001/2025 do INSS?", Set.of(notice))));

        verify(biddingResultService, never()).outcomeOf(any(BiddingEntity.class));
    }

    @Test
    void answersCostsFromTheCostSheet() throws IOException {
        classifyAs(RequestCategory.COSTS);
        answerCosts("O preço total é R$ 91.052,91.");
        UUID costSheet = uploadCostSheet("planilha-linhares-ficticia.xlsx");

        List<MessageResponse> stream = messageService.sendFirstMessage(new MessageRequest("Qual o preço?", Set.of(costSheet))).stream()
                .collectList()
                .block();

        assertThat(stream).containsExactly(
                new MessageResponse("O preço total é R$ 91.052,91.", List.of(), false),
                new MessageResponse("", List.of("planilha-linhares-ficticia.xlsx"), true)
        );
        assertThat(costSheetsSent()).contains(
                "- Preço total da proposta: R$ 91.052,91",
                "- Licenças da plataforma: quantidade 60, valor unitário R$ 9,37, cobrança mensal, total no contrato R$ 20.239,20",
                "jornada de 8 horas por semana, salário R$ 487,35",
                "encargos 71,23%",
                "  - Atividade técnica de suporte de help desk: piso de R$ 500,00 para 8 horas, salário R$ 12,65 abaixo",
                "  - Menor função ou atividade administrativa: piso de R$ 360,00 para 8 horas, salário R$ 127,35 acima"
        );
    }

    @Test
    void comparesTheBidsWithTheEstimatedValueOfTheNotice() throws IOException {
        classifyAs(RequestCategory.COSTS);
        answerCosts("O menor lance não cabe no valor estimado.");
        UUID costSheet = uploadCostSheet("planilha-linhares-ficticia.xlsx");
        BiddingEntity bidding = biddingOf("05");
        bidding.setEstimatedValue(new BigDecimal("72571.00"));
        entityManager.find(UploadedFileEntity.class, costSheet).setBidding(bidding);

        messageService.sendFirstMessage(new MessageRequest("O preço compensa?", Set.of(costSheet))).stream()
                .blockLast();

        assertThat(costSheetsSent()).contains("""
                Lances para todo o contrato:
                - Menor lance em alocação de mão de obra (lucro mínimo de 7,00%): R$ 82.417,19, R$ 9.846,19 acima do valor estimado
                - Menor lance em projeto de software (lucro mínimo de 15,00%): R$ 91.052,91, R$ 18.481,91 acima do valor estimado
                - Ponto de equilíbrio (lucro zero): R$ 76.101,70, R$ 3.530,70 acima do valor estimado
                - Preço atual da proposta: R$ 91.052,91, R$ 18.481,91 acima do valor estimado
                - Valor estimado no edital: R$ 72.571,00; nesse preço, prejuízo de R$ 3.225,29 (4,44% do preço)""");
    }

    @Test
    void pointsOutTheBidsBelowHalfOfTheEstimatedValue() throws IOException {
        classifyAs(RequestCategory.COSTS);
        answerCosts("Há indício de preço inexequível.");
        UUID costSheet = uploadCostSheet("planilha-linhares-ficticia.xlsx");
        BiddingEntity bidding = biddingOf("05");
        bidding.setEstimatedValue(new BigDecimal("180000.00"));
        entityManager.find(UploadedFileEntity.class, costSheet).setBidding(bidding);

        messageService.sendFirstMessage(new MessageRequest("O preço compensa?", Set.of(costSheet))).stream()
                .blockLast();

        assertThat(costSheetsSent()).contains(
                "R$ 82.417,19, R$ 97.582,81 abaixo do valor estimado e abaixo da metade dele",
                "R$ 91.052,91, R$ 88.947,09 abaixo do valor estimado\n",
                "nesse preço, lucro de R$ 94.911,10 (52,73% do preço)"
        );
    }

    @Test
    void ignoresTheEstimatedValueOfTheCostSheetWhenComparingTheBids() throws IOException {
        classifyAs(RequestCategory.COSTS);
        answerCosts("Não dá para concluir se compensa.");
        UUID costSheet = uploadCostSheet("modelo-planilha-custos.xlsx");

        messageService.sendFirstMessage(new MessageRequest("O preço compensa?", Set.of(costSheet))).stream()
                .blockLast();

        assertThat(costSheetsSent())
                .contains("- Preço atual da proposta: R$ 214.086,07\n- Valor estimado no edital: não informado")
                .doesNotContain("do valor estimado");
    }

    @Test
    void listsTheCollectiveAgreementOnlyWhenTheAnswerCitesIt() {
        classifyAs(RequestCategory.COSTS);
        answerCosts("Pela convenção Sindpd-SP/Seprosp 2026/2027, o piso é R$ 2.500,00.");

        MessageResponse last = messageService.sendFirstMessage(new MessageRequest("Qual o piso do help desk?", null)).stream()
                .blockLast();

        assertThat(last.sources()).containsExactly("Convenção coletiva Sindpd-SP/Seprosp 2026/2027");
    }

    @Test
    void asksTheModelEvenWithoutACostSheet() {
        classifyAs(RequestCategory.COSTS);
        answerCosts("Envie a planilha de custos.");

        assertThat(contentsOf(messageService.sendFirstMessage(new MessageRequest("Qual o preço?", null))))
                .containsExactly("Envie a planilha de custos.", "");
        assertThat(costSheetsSent()).isEqualTo("nenhuma planilha enviada nesta conversa");
    }

    @Test
    void answersCompanyQuestionFromTheProfile() {
        classifyAs(RequestCategory.COMPANY_PROFILE);
        answerAboutCompany("A certidão municipal está vencida.");

        List<MessageResponse> stream = messageService.sendFirstMessage(new MessageRequest("Quais certidões estão vencidas?", null)).stream()
                .collectList()
                .block();

        assertThat(stream).containsExactly(
                new MessageResponse("A certidão municipal está vencida.", List.of(), false),
                new MessageResponse("", List.of("Perfil da empresa"), true)
        );
        verify(companyPrompt()).user("Quais certidões estão vencidas?");
        verifyNoInteractions(chatClient, fileQuestionChatClient);
    }

    @Test
    void answersCompanyPartAfterTheLegalPart() {
        when(requestClassifier.classify(anyString(), anyString(), anyString(), anyBoolean())).thenReturn(new ClassifiedRequests(List.of(
                new ClassifiedRequest("Nossas certidões estão em dia?", RequestCategory.COMPANY_PROFILE),
                new ClassifiedRequest("O que diz o art. 63?", RequestCategory.LEGAL)
        )));
        answerQuestion("O art. 63 trata da habilitação.");
        answerAboutCompany("Não, a municipal venceu.");

        assertThat(contentsOf(messageService.sendFirstMessage(new MessageRequest("O que diz o art. 63? Nossas certidões estão em dia?", null))))
                .containsExactly("O art. 63 trata da habilitação.", "\n\n", "Não, a municipal venceu.", "");
        verify(companyPrompt()).user("Nossas certidões estão em dia?");
    }

    @Test
    void answersFileQuestionWithTheCitedPages() throws IOException {
        UUID notice = upload("edital.pdf", "Visita técnica");
        classifyAs(RequestCategory.DOCUMENT_QUESTION);
        answerFromFiles("Não exige visita (edital, p. 35).", 35, 12);

        List<MessageResponse> stream = messageService.sendFirstMessage(new MessageRequest("Precisa de visita?", Set.of(notice))).stream()
                .collectList()
                .block();

        assertThat(stream).containsExactly(
                new MessageResponse("Não exige visita (edital, p. 35).", List.of(), false),
                new MessageResponse("", List.of("edital.pdf, p. 35"), true)
        );
        verifyNoInteractions(chatClient);
    }

    @Test
    void answersRequirementsReadOnceFromTheFiles() throws IOException {
        UUID notice = upload("edital.pdf", "Habilitação", UploadedFileType.NOTICE, biddingOf("05"));
        classifyAs(RequestCategory.REQUIREMENTS);
        when(requirementReader.read(anyList())).thenReturn(new ReadRequirements(List.of(
                new ReadRequirements.ReadRequirement("edital", RequirementCategory.TECHNICAL, "Atestado de 60 licenças.", 13),
                new ReadRequirements.ReadRequirement("edital", RequirementCategory.TAX_AND_LABOR, "Regularidade com o FGTS.", 11)
        ), List.of()));
        answerRequirements("Regularidade com o FGTS (edital, p. 11).");
        FirstMessageResult first = messageService.sendFirstMessage(new MessageRequest("Quais os requisitos?", Set.of(notice)));

        List<MessageResponse> stream = first.stream()
                .collectList()
                .block();
        messageService.sendMessage(first.chatId(), new MessageRequest("E os técnicos?", null))
                .collectList()
                .block();

        assertThat(stream).containsExactly(
                new MessageResponse("Regularidade com o FGTS (edital, p. 11).", List.of(), false),
                new MessageResponse("", List.of("edital.pdf, p. 11"), true)
        );
        assertThat(requirementsListsSent()).containsOnly("""
                ## Habilitação fiscal, social e trabalhista
                - Regularidade com o FGTS. (edital, p. 11)

                ## Qualificação técnica
                - Atestado de 60 licenças. (edital, p. 13)""");
        verify(requirementReader, times(1)).read(anyList());
        verifyNoInteractions(chatClient, fileQuestionChatClient);
    }

    @Test
    void answersWhetherTheCompanyMeetsTheRequirements() throws IOException {
        UUID notice = upload("edital.pdf", "Habilitação", UploadedFileType.NOTICE, biddingOf("05"));
        classifyAs(RequestCategory.COMPLIANCE);
        when(requirementReader.read(anyList())).thenReturn(new ReadRequirements(List.of(
                new ReadRequirements.ReadRequirement("edital", RequirementCategory.TAX_AND_LABOR, "Regularidade com a Fazenda Municipal.", 12),
                new ReadRequirements.ReadRequirement("edital", RequirementCategory.DECLARATIONS, "Declaração de que não emprega menor.", 3)
        ), List.of()));
        when(requirementComparer.compare(anyString(), anyString(), anyList())).thenReturn(new ReadComparisons(List.of(
                new ReadComparisons.ReadComparison(1, ComplianceSituation.RESOLVABLE, "A certidão municipal venceu.")
        )));
        answerCompliance("A certidão municipal venceu (edital, p. 12).");
        String today = LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));

        List<MessageResponse> stream = messageService.sendFirstMessage(new MessageRequest("Atendemos?", Set.of(notice))).stream()
                .collectList()
                .block();

        assertThat(stream).containsExactly(
                new MessageResponse("O certame não informa a data da sessão. Conferi a validade das certidões com a data de hoje, "
                        + today + ".\n\n", List.of(), false),
                new MessageResponse("A certidão municipal venceu (edital, p. 12).", List.of(), false),
                new MessageResponse("", List.of("edital.pdf, p. 12"), true)
        );
        assertThat(complianceParamsSent("conference")).containsOnly("""
                ## Contagem
                - Pendência resolvível: 1
                - Só declarar ou não se aplica: 1

                ## Pendência resolvível
                - Regularidade com a Fazenda Municipal. Motivo: A certidão municipal venceu. (edital, p. 12)""");
        assertThat(complianceParamsSent("renewal")).containsOnly("Em cada certidão vencida, diga que ela precisa ser renovada.");
        verify(requirementComparer).compare(anyString(),
                argThat(profile -> profile.startsWith("Data da conferência: " + today)),
                argThat(requirements -> requirements.size() == 1));
    }

    @Test
    void answersTheTeamCitedRoleByRole() throws IOException {
        UUID notice = upload("edital.pdf", "Perfil dos profissionais", UploadedFileType.NOTICE, biddingOf("05"));
        classifyAs(RequestCategory.TEAM);
        when(requirementReader.read(anyList())).thenReturn(new ReadRequirements(List.of(), List.of(
                new ReadRequirements.ReadTeamRole("edital", "Analista-desenvolvedor", null, "Superior em TI e 3 anos de experiência.", ProofMoment.CONTRACT, 63)
        )));
        answerTeam("Analista-desenvolvedor (edital, p. 63).");

        List<MessageResponse> stream = messageService.sendFirstMessage(new MessageRequest("Monte a equipe", Set.of(notice))).stream()
                .collectList()
                .block();

        assertThat(stream).containsExactly(
                new MessageResponse("Analista-desenvolvedor (edital, p. 63).", List.of(), false),
                new MessageResponse("", List.of("edital.pdf, p. 63"), true)
        );
        assertThat(teamParamsSent("costSheetRoles")).containsOnly("nenhuma planilha deste certame foi enviada");
        assertThat(teamParamsSent("roles")).containsOnly("""
                ## Analista-desenvolvedor (edital, p. 63)
                - Quantidade: não fixada
                - Qualificações: Superior em TI e 3 anos de experiência.
                - Quando comprovar: Na contratação""");
    }

    @Test
    void comparesTheTeamWithTheCostSheetOfTheSameBidding() throws IOException {
        UUID costSheet = uploadCostSheet("planilha-linhares-ficticia.xlsx");
        BiddingEntity bidding = biddingOf("05");
        entityManager.find(UploadedFileEntity.class, costSheet).setBidding(bidding);
        UUID notice = upload("edital.pdf", "Perfil dos profissionais", UploadedFileType.NOTICE, bidding);
        classifyAs(RequestCategory.TEAM);
        when(requirementReader.read(anyList())).thenReturn(new ReadRequirements(List.of(), List.of(
                new ReadRequirements.ReadTeamRole("edital", "Analista-desenvolvedor", "2", "Superior em TI.", ProofMoment.CONTRACT, 63)
        )));
        answerTeam("Falta o analista-desenvolvedor (edital, p. 63).");

        MessageResponse last = messageService.sendFirstMessage(new MessageRequest("Falta algum cargo na planilha?", Set.of(notice, costSheet))).stream()
                .blockLast();

        assertThat(last.sources()).containsExactly("edital.pdf, p. 63", "planilha-linhares-ficticia.xlsx");
        assertThat(teamParamsSent("costSheetRoles")).containsOnly("- Analista de suporte (parcial): quantidade 1, jornada de 8 horas por semana");
    }

    @Test
    void ignoresTheCostSheetOfAnotherBidding() throws IOException {
        UUID costSheet = uploadCostSheet("planilha-linhares-ficticia.xlsx");
        UUID notice = upload("edital.pdf", "Perfil dos profissionais", UploadedFileType.NOTICE, biddingOf("77"));
        classifyAs(RequestCategory.TEAM);
        when(requirementReader.read(anyList())).thenReturn(new ReadRequirements(List.of(), List.of(
                new ReadRequirements.ReadTeamRole("edital", "Analista-desenvolvedor", "2", "Superior em TI.", ProofMoment.CONTRACT, 63)
        )));
        answerTeam("Analista-desenvolvedor (edital, p. 63).");

        messageService.sendFirstMessage(new MessageRequest("Monte a equipe", Set.of(notice, costSheet))).stream()
                .blockLast();

        assertThat(teamParamsSent("costSheetRoles")).containsOnly("nenhuma planilha deste certame foi enviada");
    }

    @Test
    void warnsWhenTheBiddingAsksForNoTeam() throws IOException {
        UUID notice = upload("edital.pdf", "Habilitação", UploadedFileType.NOTICE, biddingOf("05"));
        classifyAs(RequestCategory.TEAM);
        when(requirementReader.read(anyList())).thenReturn(new ReadRequirements(List.of(), List.of()));
        nameChat();

        assertThat(contentsOf(messageService.sendFirstMessage(new MessageRequest("Monte a equipe", Set.of(notice)))))
                .containsExactly("Não encontrei exigências de profissionais nos arquivos enviados.", "");
        verifyNoInteractions(teamChatClient);
    }

    @Test
    void answersTheClausesGroupedByRisk() throws IOException {
        UUID notice = upload("edital.pdf", "Das sanções", UploadedFileType.NOTICE, biddingOf("05"));
        classifyAs(RequestCategory.CLAUSES_AND_RISKS);
        when(clauseService.clausesOf(any(BiddingFiles.class))).thenReturn(List.of(
                clause(ClauseTopic.PAYMENT, "Pagamento em 30 dias.", 28, RiskLevel.NORMAL, "Dentro de 30 dias.", null),
                clause(ClauseTopic.PENALTIES, "Mora de 0,5% ao dia.", 31, RiskLevel.HEAVY, "Passa de 0,33% ao dia.", "Lei 13.303/2016, art. 83"),
                clause(ClauseTopic.CONTRACT_GUARANTEE, "Garantia de 10%.", 32, RiskLevel.ILLEGAL_SIGN, "Passa do limite de 5%.", "Lei 13.303/2016, art. 70, § 2º")
        ));
        answerClauses("Mora de 0,5% ao dia (edital, p. 31).");

        List<MessageResponse> stream = messageService.sendFirstMessage(new MessageRequest("Quais os riscos desse edital?", Set.of(notice))).stream()
                .collectList()
                .block();

        assertThat(stream).containsExactly(
                new MessageResponse("Mora de 0,5% ao dia (edital, p. 31).", List.of(), false),
                new MessageResponse("", List.of("edital.pdf, p. 31"), true)
        );
        assertThat(clausesParamsSent("illegalClauses")).containsOnly(
                "- Garantia contratual (edital, p. 32): Garantia de 10%. Motivo: Passa do limite de 5%. Fundamento: Lei 13.303/2016, art. 70, § 2º.");
        assertThat(clausesParamsSent("heavyClauses")).containsOnly(
                "- Multas e sanções (edital, p. 31): Mora de 0,5% ao dia. Motivo: Passa de 0,33% ao dia.");
        assertThat(clausesParamsSent("normalClauses")).containsOnly(
                "- Prazo de pagamento (edital, p. 28): Pagamento em 30 dias. Motivo: Dentro de 30 dias.");
        assertThat(clausesParamsSent("absentTopics")).containsOnly(
                "Glosas e níveis de serviço, Reajuste, Rescisão, Prazos de início e entrega, Responsabilidades e obrigações pesadas");
    }

    @Test
    void warnsWhenTheBiddingHasNoRiskyClauses() throws IOException {
        UUID notice = upload("edital.pdf", "Do objeto", UploadedFileType.NOTICE, biddingOf("05"));
        classifyAs(RequestCategory.CLAUSES_AND_RISKS);
        when(clauseService.clausesOf(any(BiddingFiles.class))).thenReturn(List.of());
        nameChat();

        assertThat(contentsOf(messageService.sendFirstMessage(new MessageRequest("Quais os riscos?", Set.of(notice)))))
                .containsExactly("Não encontrei cláusulas de custo ou risco nos arquivos enviados.", "");
        verifyNoInteractions(clausesChatClient);
    }

    @Test
    void answersTheInconsistenciesWithBothSides() throws IOException {
        UUID notice = upload("edital.pdf", "Da garantia", UploadedFileType.NOTICE, biddingOf("05"));
        classifyAs(RequestCategory.INCONSISTENCIES);
        when(inconsistencyService.inconsistenciesOf(any(BiddingFiles.class))).thenReturn(List.of(
                inconsistency("O TR dispensa a garantia e a minuta exige 3%.", 35, "11.1. Não haverá garantia.", 61, "18.1. Garantia de 3%."),
                inconsistency("Item 8.2.4 repete o 8.2.3.", 33, "8.2.4. Integração por API.", null, null)
        ));
        answerInconsistencies("A garantia diverge (edital, p. 35) (edital, p. 61).");

        List<MessageResponse> stream = messageService.sendFirstMessage(new MessageRequest("O edital e o TR se contradizem?", Set.of(notice))).stream()
                .collectList()
                .block();

        assertThat(stream).containsExactly(
                new MessageResponse("A garantia diverge (edital, p. 35) (edital, p. 61).", List.of(), false),
                new MessageResponse("\n\nVale pedir esclarecimento ao órgão sobre esses pontos antes da sessão.", List.of(), false),
                new MessageResponse("", List.of("edital.pdf, p. 35", "edital.pdf, p. 61"), true)
        );
        assertThat(inconsistenciesParamsSent()).containsOnly("""
                ## O TR dispensa a garantia e a minuta exige 3%.
                - Trecho (edital, p. 35): 11.1. Não haverá garantia.
                - Outro trecho (edital, p. 61): 18.1. Garantia de 3%.
                - Efeito na proposta: Muda o custo da proposta.

                ## Item 8.2.4 repete o 8.2.3.
                - Trecho (edital, p. 33): 8.2.4. Integração por API.
                - Efeito na proposta: Muda o custo da proposta.""");
    }

    @Test
    void draftsAPetitionWithThePagesItCites() throws IOException {
        UUID notice = upload("edital.pdf", "Das multas", UploadedFileType.NOTICE, biddingOf("05"));
        classifyAs(RequestCategory.CHALLENGE);
        PageReference penalty = new PageReference("edital.pdf", "edital", 31);
        PageReference deadline = new PageReference("edital.pdf", "edital", 14);
        when(challengePreparer.prepare(any(BiddingFiles.class), eq("Redija a impugnação"), anyList())).thenReturn(new ChallengeMaterial(
                ChallengeType.IMPUGNATION, "- Multa de 50% (edital, p. 31)",
                List.of(new Document("Multa de 50%", penalty.toMetadata())), List.of(),
                new ChallengeDeadline(null, deadline, "Prazo de 3 dias úteis (edital, p. 14).")));
        draftChallenge("A multa de 50% é ilegal (edital, p. 31). Prazo: 3 dias úteis (edital, p. 14).");

        List<MessageResponse> stream = messageService.sendFirstMessage(new MessageRequest("Redija a impugnação", Set.of(notice))).stream()
                .collectList()
                .block();

        assertThat(stream).containsExactly(
                new MessageResponse("A multa de 50% é ilegal (edital, p. 31). Prazo: 3 dias úteis (edital, p. 14).", List.of(), false),
                new MessageResponse("", List.of("edital.pdf, p. 14", "edital.pdf, p. 31", "Perfil da empresa"), true)
        );
    }

    @Test
    void warnsWhenTheBiddingHasNoInconsistencies() throws IOException {
        UUID notice = upload("edital.pdf", "Do objeto", UploadedFileType.NOTICE, biddingOf("05"));
        classifyAs(RequestCategory.INCONSISTENCIES);
        when(inconsistencyService.inconsistenciesOf(any(BiddingFiles.class))).thenReturn(List.of());
        nameChat();

        assertThat(contentsOf(messageService.sendFirstMessage(new MessageRequest("Tem contradição?", Set.of(notice)))))
                .containsExactly("Não encontrei inconsistências que afetem a proposta nos arquivos enviados.", "");
        verifyNoInteractions(inconsistenciesChatClient);
    }

    @Test
    void recommendsWithTheWholeAnalysisOfTheBidding() throws IOException {
        UUID costSheet = uploadCostSheet("planilha-linhares-ficticia.xlsx");
        BiddingEntity bidding = biddingOf("05");
        bidding.setEstimatedValue(new BigDecimal("72571.00"));
        entityManager.find(UploadedFileEntity.class, costSheet).setBidding(bidding);
        UUID notice = upload("edital.pdf", "Habilitação", UploadedFileType.NOTICE, bidding);
        classifyAs(RequestCategory.RECOMMENDATION);
        when(requirementReader.read(anyList())).thenReturn(new ReadRequirements(
                List.of(new ReadRequirements.ReadRequirement("edital", RequirementCategory.TECHNICAL, "Atestado de 60 licenças.", 13)),
                List.of(
                        new ReadRequirements.ReadTeamRole("edital", "Gerente", "1", "Superior em TI.", ProofMoment.HABILITATION, 14),
                        new ReadRequirements.ReadTeamRole("edital", "Analista", "2", "Superior em TI.", ProofMoment.CONTRACT, 63)
                )));
        when(requirementComparer.compare(anyString(), anyString(), anyList())).thenReturn(new ReadComparisons(List.of(
                new ReadComparisons.ReadComparison(1, ComplianceSituation.FAILS, "Nenhum atestado de licenças.")
        )));
        when(clauseService.clausesOf(any(BiddingFiles.class))).thenReturn(List.of(
                clause(ClauseTopic.PAYMENT, "Pagamento em 30 dias.", 28, RiskLevel.NORMAL, "Dentro de 30 dias.", null),
                clause(ClauseTopic.PENALTIES, "Mora de 0,5% ao dia.", 31, RiskLevel.HEAVY, "Passa de 0,33% ao dia.", null)
        ));
        when(inconsistencyService.inconsistenciesOf(any(BiddingFiles.class))).thenReturn(List.of(
                inconsistency("Garantia contratual", 35, "Garantia de 5%.", null, null)
        ));
        recommend("Não participe: falta o atestado (edital, p. 13). A mora é alta (edital, p. 31).");

        MessageResponse last = messageService.sendFirstMessage(new MessageRequest("Vale a pena participar?", Set.of(notice, costSheet))).stream()
                .blockLast();

        assertThat(last.sources()).containsExactly("edital.pdf, p. 13", "edital.pdf, p. 31", "planilha-linhares-ficticia.xlsx");
        assertThat(recommendationParamSent("conference")).contains("Atestado de 60 licenças. Motivo: Nenhum atestado de licenças. (edital, p. 13)");
        assertThat(recommendationParamSent("habilitationRoles")).contains("Gerente (edital, p. 14)").doesNotContain("Analista");
        assertThat(recommendationParamSent("clauses")).isEqualTo(
                "- Multas e sanções (edital, p. 31): Mora de 0,5% ao dia. Motivo: Passa de 0,33% ao dia. Avaliação: Pesada.");
        assertThat(recommendationParamSent("inconsistencies")).startsWith("## Garantia contratual");
        assertThat(recommendationParamSent("bids")).contains("R$ 91.052,91, R$ 18.481,91 acima do valor estimado").doesNotContain("Mão de obra:");
    }

    @Test
    void recommendsWithoutACostSheet() throws IOException {
        UUID notice = upload("edital.pdf", "Habilitação", UploadedFileType.NOTICE, biddingOf("05"));
        classifyAs(RequestCategory.RECOMMENDATION);
        when(requirementReader.read(anyList())).thenReturn(new ReadRequirements(List.of(), List.of()));
        when(requirementComparer.compare(anyString(), anyString(), anyList())).thenReturn(new ReadComparisons(List.of()));
        when(clauseService.clausesOf(any(BiddingFiles.class))).thenReturn(List.of());
        when(inconsistencyService.inconsistenciesOf(any(BiddingFiles.class))).thenReturn(List.of());
        recommend("Participe com ressalvas: falta a planilha.");

        MessageResponse last = messageService.sendFirstMessage(new MessageRequest("Vale a pena participar?", Set.of(notice))).stream()
                .blockLast();

        assertThat(last.sources()).isEmpty();
        assertThat(recommendationParamSent("session")).startsWith("O certame não informa a data da sessão.");
        assertThat(recommendationParamSent("habilitationRoles")).isEqualTo("nenhuma");
        assertThat(recommendationParamSent("bids")).startsWith("nenhuma planilha deste certame foi enviada");
    }

    @Test
    void remembersFilesSentEarlierInTheChat() throws IOException {
        UUID notice = upload("edital.pdf", "Visita técnica");
        classifyAs(RequestCategory.DOCUMENT_QUESTION);
        answerFromFiles("Não exige visita (edital, p. 35).", 35);
        FirstMessageResult first = messageService.sendFirstMessage(new MessageRequest("Precisa de visita?", Set.of(notice)));
        contentsOf(first);

        List<MessageResponse> stream = messageService.sendMessage(first.chatId(), new MessageRequest("Tem certeza?", null))
                .collectList()
                .block();

        assertThat(stream).last().isEqualTo(new MessageResponse("", List.of("edital.pdf, p. 35"), true));
        verify(requestClassifier).classify("Tem certeza?", "Precisa de visita?", "Não exige visita (edital, p. 35).", true);
    }

    @Test
    void asksForTheFileWhenTheChatHasNone() {
        classifyAs(RequestCategory.DOCUMENT_QUESTION);
        nameChat();

        assertThat(contentsOf(messageService.sendFirstMessage(new MessageRequest("Qual a data da sessão?", null))))
                .containsExactly("Para consultar essa informação, preciso do arquivo. Envie nesta conversa o edital ou o termo de referência.", "");
        verifyNoInteractions(chatClient, fileQuestionChatClient);
    }

    @Test
    void answersLegalPartBeforeTheFilePart() throws IOException {
        UUID notice = upload("edital.pdf", "Impugnação");
        when(requestClassifier.classify(anyString(), anyString(), anyString(), anyBoolean())).thenReturn(new ClassifiedRequests(List.of(
                new ClassifiedRequest("Prazo no edital?", RequestCategory.DOCUMENT_QUESTION),
                new ClassifiedRequest("Prazo na lei?", RequestCategory.LEGAL)
        )));
        answerQuestion("Na lei, 3 dias úteis.");
        answerFromFiles("No edital também (edital, p. 14).", 14);

        assertThat(contentsOf(messageService.sendFirstMessage(new MessageRequest("Prazo na lei? Prazo no edital?", Set.of(notice)))))
                .containsExactly("Na lei, 3 dias úteis.", "\n\n", "No edital também (edital, p. 14).", "");
        verify(chatClient.prompt()).user("Prazo na lei?");
        verify(fileQuestionChatClient.prompt()).user("Prazo no edital?");
    }

    @Test
    void summarizesFilesSentWithVagueText() throws IOException {
        UUID notice = upload("edital.pdf", "Contratação de suporte técnico");
        classifyAs(RequestCategory.OTHER);
        answerAboutFiles("Este é um edital de suporte técnico.");
        when(titleChatClient.prompt().user("Arquivo: edital.pdf\nContratação de suporte técnico").call().content())
                .thenReturn("Suporte técnico");

        FirstMessageResult result = messageService.sendFirstMessage(new MessageRequest("O que acha?", Set.of(notice)));

        assertThat(contentsOf(result)).containsExactly("Este é um edital de suporte técnico.", "");
        assertThat(chatService.get(result.chatId()).title()).isEqualTo("Suporte técnico");
        verifyNoInteractions(chatClient);
    }

    @Test
    void classifiesWithThePreviousQuestionAndAnswer() {
        answerQuestion("Dispensa é a contratação direta.");
        FirstMessageResult first = messageService.sendFirstMessage(new MessageRequest("O que é dispensa?", null));
        contentsOf(first);

        messageService.sendMessage(first.chatId(), new MessageRequest("E até que valor?", null)).collectList().block();

        verify(requestClassifier).classify("O que é dispensa?", "", "", false);
        verify(requestClassifier).classify("E até que valor?", "O que é dispensa?", "Dispensa é a contratação direta.", false);
    }

    @Test
    void rejectsUnknownFileWithoutCreatingChat() {
        MessageRequest request = new MessageRequest("Analise", Set.of(UUID.randomUUID()));

        assertThatThrownBy(() -> messageService.sendFirstMessage(request)).isInstanceOf(EntityNotFoundException.class);
        assertThat(chatRepository.count()).isZero();
    }

    @Test
    void answersEachBiddingUnderItsOwnTitle() throws IOException {
        Set<UUID> notices = twoNotices();
        classifyAs(RequestCategory.DOCUMENT_QUESTION);
        when(biddingMentions.in(anyString(), anyList())).thenAnswer(call -> call.getArgument(1));
        answerFromFiles("A sessão é em abril (edital, p. 1).", 1);

        List<String> contents = contentsOf(messageService.sendFirstMessage(new MessageRequest("Qual a data de cada um?", notices)));

        assertThat(contents).containsSubsequence("A sessão é em abril (edital, p. 1).", "A sessão é em abril (edital, p. 1).");
        assertThat(String.join("", contents))
                .contains("**Certame 5/2026 - SAAE de Linhares**\n\n")
                .contains("\n\n**Certame 90066/2026 - Senado Federal**\n\n");
    }

    @Test
    void asksWhichBiddingAndThenAnswersThePendingQuestion() throws IOException {
        Set<UUID> notices = twoNotices();
        classifyAs(RequestCategory.DOCUMENT_QUESTION);
        when(biddingMentions.in(anyString(), anyList())).thenAnswer(call -> mentioned(call.getArgument(0), call.getArgument(1)));
        answerFromFiles("A sessão é em julho (edital, p. 1).", 1);

        FirstMessageResult first = messageService.sendFirstMessage(new MessageRequest("Qual a data da sessão?", notices));
        String question = contentsOf(first).get(0).replace(System.lineSeparator(), "\n");
        List<MessageResponse> answer = messageService.sendMessage(first.chatId(), new MessageRequest("do Senado", null))
                .collectList()
                .block();

        assertThat(question).startsWith("Esta conversa tem arquivos de mais de um certame. De qual deles você está falando?\n- Certame ");
        assertThat(answer).extracting(MessageResponse::content).containsExactly("A sessão é em julho (edital, p. 1).", "");
        verify(requestClassifier).classify(eq("Qual a data da sessão? do Senado"), anyString(), anyString(), eq(true));
        assertThat(questionsAskedAboutFiles()).containsExactly("Qual a data da sessão?");
        assertThat(historyOf(first.chatId())).extracting(MessageHistoryResponse::content).contains("do Senado");
    }

    @Test
    void continuesWithTheBiddingOfThePreviousAnswer() throws IOException {
        Set<UUID> notices = twoNotices();
        classifyAs(RequestCategory.DOCUMENT_QUESTION);
        when(biddingMentions.in(anyString(), anyList())).thenAnswer(call -> mentioned(call.getArgument(0), call.getArgument(1)));
        answerFromFiles("O pagamento é em 30 dias (edital, p. 9).", 9);
        FirstMessageResult first = messageService.sendFirstMessage(new MessageRequest("Qual a vigência no Senado?", notices));
        contentsOf(first);
        UUID chatId = first.chatId();

        List<MessageResponse> answer = messageService.sendMessage(chatId, new MessageRequest("e o pagamento?", null))
                .collectList()
                .block();

        assertThat(answer).extracting(MessageResponse::content).containsExactly("O pagamento é em 30 dias (edital, p. 9).", "");
        assertThat(answeredBiddingsIn(chatId)).containsOnly("Senado Federal");
    }

    private List<String> questionsAskedAboutFiles() {
        ArgumentCaptor<String> questions = ArgumentCaptor.forClass(String.class);
        verify(fileQuestionChatClient.prompt(), atLeastOnce()).user(questions.capture());

        return questions.getAllValues()
                .stream()
                .filter(question -> !question.isEmpty())
                .distinct()
                .toList();
    }

    private Set<UUID> twoNotices() throws IOException {
        UUID linhares = upload("edital-linhares.pdf", "Edital 5", UploadedFileType.NOTICE, biddingOf("5", "SAAE de Linhares"));
        UUID senate = upload("edital-senado.pdf", "Edital 90066", UploadedFileType.NOTICE, biddingOf("90066", "Senado Federal"));

        return Set.of(linhares, senate);
    }

    private List<BiddingFiles> mentioned(String question, List<BiddingFiles> biddings) {
        return biddings.stream()
                .filter(bidding -> question.contains("Senado") && bidding.label().contains("Senado"))
                .toList();
    }

    private List<String> answeredBiddingsIn(UUID chatId) {
        entityManager.flush();

        return jdbcTemplate.queryForList("""
                SELECT b.agency_name
                FROM message_biddings mb
                JOIN messages m ON m.id = mb.message_id
                JOIN biddings b ON b.id = mb.bidding_id
                WHERE m.chat_id = ?
                """, String.class, chatId);
    }

    private void classifyAs(RequestCategory... categories) {
        List<ClassifiedRequest> requests = Arrays.stream(categories)
                .map(category -> new ClassifiedRequest("", category))
                .toList();

        when(requestClassifier.classify(anyString(), anyString(), anyString(), anyBoolean())).thenReturn(new ClassifiedRequests(requests));
    }

    private void nameChat() {
        when(titleChatClient.prompt().user(anyString()).call().content()).thenReturn("Licitação");
    }

    private ChatClientResponse responseWith(String answer) {
        return new ChatClientResponse(new ChatResponse(List.of(new Generation(new AssistantMessage(answer)))), Map.of());
    }

    private void answerQuestion(String answer) {
        nameChat();

        when(chatClient.prompt().user(anyString()).advisors(any(Consumer.class)).stream().chatClientResponse())
                .thenReturn(Flux.just(responseWith(answer)));
    }

    private void answerFromFiles(String answer, int... pages) {
        nameChat();

        List<Document> chunks = Arrays.stream(pages)
                .mapToObj(page -> new Document("texto", PageReference.of("edital.pdf", "NOTICE", page).toMetadata()))
                .toList();
        ChatClientResponse response = responseWith(answer).mutate()
                .context(Map.of(RetrievalAugmentationAdvisor.DOCUMENT_CONTEXT, chunks))
                .build();

        when(fileQuestionChatClient.prompt().user(anyString()).advisors(any(Consumer.class)).advisors(any(Consumer.class)).stream().chatClientResponse())
                .thenReturn(Flux.just(response));
    }

    private List<String> contentsOf(FirstMessageResult result) {
        return result.stream()
                .map(MessageResponse::content)
                .collectList()
                .block();
    }

    private UUID uploadCostSheet(String file) throws IOException {
        return uploadedFileService.upload(file, new ClassPathResource("evals/files/" + file).getContentAsByteArray()).id();
    }

    private void answerCosts(String answer) {
        nameChat();

        when(costsChatClient.prompt().system(any(Consumer.class)).user(anyString()).tools(any(BidCalculator.class)).toolContext(anyMap()).advisors(any(Consumer.class)).stream().chatClientResponse())
                .thenReturn(Flux.just(responseWith(answer)));
    }

    private String costSheetsSent() {
        ArgumentCaptor<Consumer<ChatClient.PromptSystemSpec>> system = ArgumentCaptor.forClass(Consumer.class);
        verify(costsChatClient.prompt(), atLeastOnce()).system(system.capture());

        return system.getAllValues()
                .stream()
                .filter(Objects::nonNull)
                .map(consumer -> paramOf(consumer, "costSheets").toString())
                .findFirst()
                .orElseThrow();
    }

    private ChatClient.ChatClientRequestSpec companyPrompt() {
        return companyQuestionChatClient.prompt()
                .system(system -> {});
    }

    private void answerAboutCompany(String answer) {
        nameChat();

        when(companyQuestionChatClient.prompt().system(any(Consumer.class)).user(anyString()).advisors(any(Consumer.class)).stream().chatClientResponse())
                .thenReturn(Flux.just(responseWith(answer)));
    }

    private AskedBidding asksAbout(String number) {
        AskedBidding asked = new AskedBidding(List.of("INSS"), "INSS", "Pregão", number, "", "Quem ganhou?");
        when(askedBiddingReader.read(anyString(), anyList(), anyList())).thenReturn(asked);

        return asked;
    }

    private void answerResults(String answer) {
        nameChat();
        when(askedBiddingReader.read(anyString(), anyList(), anyList())).thenReturn(new AskedBidding(null, null, null, null, null, null));

        when(resultsChatClient.prompt().system(any(Consumer.class)).user(anyString()).advisors(any(Consumer.class)).stream().chatClientResponse())
                .thenReturn(Flux.just(responseWith(answer)));
    }

    private FirstMessageResult findSecurityBiddings(List<BiddingEntity> found) {
        classifyAs(RequestCategory.SIMILAR_BIDDINGS);
        answerSimilarBiddings("Encontrei.", "vigilância");
        when(similarBiddingFinder.find("vigilância", List.of())).thenReturn(found);

        FirstMessageResult first = messageService.sendFirstMessage(new MessageRequest("Já tivemos algum de vigilância?", null));
        contentsOf(first);

        return first;
    }

    private void answerSimilarBiddings(String answer, String subject) {
        nameChat();
        when(soughtSubjectReader.read(anyString())).thenReturn(subject);

        when(similarBiddingsChatClient.prompt().system(any(Consumer.class)).user(anyString()).advisors(any(Consumer.class)).stream().chatClientResponse())
                .thenReturn(Flux.just(responseWith(answer)));
    }

    @SuppressWarnings("unchecked")
    private String similarBiddingsSent() {
        ArgumentCaptor<Consumer<ChatClient.PromptSystemSpec>> system = ArgumentCaptor.forClass(Consumer.class);
        verify(similarBiddingsChatClient.prompt(), atLeastOnce()).system(system.capture());

        return system.getAllValues()
                .stream()
                .filter(Objects::nonNull)
                .map(consumer -> paramOf(consumer, "biddings").toString())
                .findFirst()
                .orElseThrow();
    }

    private BiddingResultEntity resultOf(String winner, String total) {
        BiddingResultEntity result = new BiddingResultEntity();
        result.setItemNumber(1);
        result.setItemDescription("Licenças");
        result.setWinnerName(winner);
        result.setWinnerDocument("03063803000183");
        result.setQuantity(BigDecimal.ONE);
        result.setUnitPrice(new BigDecimal(total));
        result.setTotalPrice(new BigDecimal(total));
        result.setResultDate(LocalDate.of(2026, 8, 10));

        return result;
    }

    @SuppressWarnings("unchecked")
    private String outcomeSent() {
        ArgumentCaptor<Consumer<ChatClient.PromptSystemSpec>> system = ArgumentCaptor.forClass(Consumer.class);
        verify(resultsChatClient.prompt(), atLeastOnce()).system(system.capture());

        return system.getAllValues()
                .stream()
                .filter(Objects::nonNull)
                .map(consumer -> paramOf(consumer, "outcome").toString())
                .findFirst()
                .orElseThrow();
    }

    private void answerRequirements(String answer) {
        nameChat();

        when(requirementsChatClient.prompt().system(any(Consumer.class)).user(anyString()).advisors(any(Consumer.class)).stream().chatClientResponse())
                .thenReturn(Flux.just(responseWith(answer)));
    }

    private void answerCompliance(String answer) {
        nameChat();

        when(complianceChatClient.prompt().system(any(Consumer.class)).user(anyString()).advisors(any(Consumer.class)).stream().chatClientResponse())
                .thenReturn(Flux.just(responseWith(answer)));
    }

    private void answerTeam(String answer) {
        nameChat();

        when(teamChatClient.prompt().system(any(Consumer.class)).user(anyString()).advisors(any(Consumer.class)).stream().chatClientResponse())
                .thenReturn(Flux.just(responseWith(answer)));
    }

    private void answerClauses(String answer) {
        nameChat();

        when(clausesChatClient.prompt().system(any(Consumer.class)).user(anyString()).advisors(any(Consumer.class)).stream().chatClientResponse())
                .thenReturn(Flux.just(responseWith(answer)));
    }

    @SuppressWarnings("unchecked")
    private List<Object> clausesParamsSent(String name) {
        ArgumentCaptor<Consumer<ChatClient.PromptSystemSpec>> system = ArgumentCaptor.forClass(Consumer.class);
        verify(clausesChatClient.prompt(), atLeastOnce()).system(system.capture());

        return system.getAllValues()
                .stream()
                .filter(Objects::nonNull)
                .map(consumer -> paramOf(consumer, name))
                .toList();
    }

    private void draftChallenge(String answer) {
        nameChat();

        when(challengeDraftingChatClient.prompt().system(any(Consumer.class)).user(anyString()).advisors(any(Consumer.class)).stream().chatClientResponse())
                .thenReturn(Flux.just(responseWith(answer)));
    }

    private void recommend(String answer) {
        nameChat();

        when(recommendationChatClient.prompt().system(any(Consumer.class)).user(anyString()).advisors(any(Consumer.class)).stream().chatClientResponse())
                .thenReturn(Flux.just(responseWith(answer)));
    }

    @SuppressWarnings("unchecked")
    private String recommendationParamSent(String name) {
        ArgumentCaptor<Consumer<ChatClient.PromptSystemSpec>> system = ArgumentCaptor.forClass(Consumer.class);
        verify(recommendationChatClient.prompt(), atLeastOnce()).system(system.capture());

        return system.getAllValues()
                .stream()
                .filter(Objects::nonNull)
                .map(consumer -> paramOf(consumer, name).toString())
                .findFirst()
                .orElseThrow();
    }

    private void answerInconsistencies(String answer) {
        nameChat();

        when(inconsistenciesChatClient.prompt().system(any(Consumer.class)).user(anyString()).advisors(any(Consumer.class)).stream().chatClientResponse())
                .thenReturn(Flux.just(responseWith(answer)));
    }

    @SuppressWarnings("unchecked")
    private List<Object> inconsistenciesParamsSent() {
        ArgumentCaptor<Consumer<ChatClient.PromptSystemSpec>> system = ArgumentCaptor.forClass(Consumer.class);
        verify(inconsistenciesChatClient.prompt(), atLeastOnce()).system(system.capture());

        return system.getAllValues()
                .stream()
                .filter(Objects::nonNull)
                .map(consumer -> paramOf(consumer, "inconsistencies"))
                .toList();
    }

    private InconsistencyEntity inconsistency(String description, int page, String excerpt, Integer otherPage, String otherExcerpt) {
        UploadedFileEntity file = new UploadedFileEntity();
        file.setName("edital.pdf");
        file.setType(UploadedFileType.NOTICE);
        InconsistencyEntity inconsistency = new InconsistencyEntity();
        inconsistency.setUploadedFile(file);
        inconsistency.setPage(page);
        inconsistency.setExcerpt(excerpt);
        inconsistency.setDescription(description);
        inconsistency.setProposalEffect("Muda o custo da proposta.");

        if (otherPage != null) {
            inconsistency.setOtherUploadedFile(file);
            inconsistency.setOtherPage(otherPage);
            inconsistency.setOtherExcerpt(otherExcerpt);
        }

        return inconsistency;
    }

    private ClauseEntity clause(ClauseTopic topic, String description, int page, RiskLevel riskLevel, String reason, String legalBasis) {
        UploadedFileEntity file = new UploadedFileEntity();
        file.setName("edital.pdf");
        file.setType(UploadedFileType.NOTICE);
        ClauseEntity clause = new ClauseEntity();
        clause.setUploadedFile(file);
        clause.setTopic(topic);
        clause.setDescription(description);
        clause.setPage(page);
        clause.setRiskLevel(riskLevel);
        clause.setRiskReason(reason);
        clause.setLegalBasis(legalBasis);

        return clause;
    }

    @SuppressWarnings("unchecked")
    private List<Object> teamParamsSent(String name) {
        ArgumentCaptor<Consumer<ChatClient.PromptSystemSpec>> system = ArgumentCaptor.forClass(Consumer.class);
        verify(teamChatClient.prompt(), atLeastOnce()).system(system.capture());

        return system.getAllValues()
                .stream()
                .filter(Objects::nonNull)
                .map(consumer -> paramOf(consumer, name))
                .toList();
    }

    @SuppressWarnings("unchecked")
    private List<Object> complianceParamsSent(String name) {
        ArgumentCaptor<Consumer<ChatClient.PromptSystemSpec>> system = ArgumentCaptor.forClass(Consumer.class);
        verify(complianceChatClient.prompt(), atLeastOnce()).system(system.capture());

        return system.getAllValues()
                .stream()
                .filter(Objects::nonNull)
                .map(consumer -> paramOf(consumer, name))
                .toList();
    }

    private Object paramOf(Consumer<ChatClient.PromptSystemSpec> system, String name) {
        ChatClient.PromptSystemSpec spec = mock(ChatClient.PromptSystemSpec.class, Answers.RETURNS_SELF);
        ArgumentCaptor<Object> value = ArgumentCaptor.forClass(Object.class);
        system.accept(spec);
        verify(spec).param(eq(name), value.capture());

        return value.getValue();
    }

    @SuppressWarnings("unchecked")
    private List<Object> requirementsListsSent() {
        ArgumentCaptor<Consumer<ChatClient.PromptSystemSpec>> system = ArgumentCaptor.forClass(Consumer.class);
        verify(requirementsChatClient.prompt(), atLeastOnce()).system(system.capture());

        return system.getAllValues()
                .stream()
                .filter(Objects::nonNull)
                .map(this::requirementsParamOf)
                .toList();
    }

    private Object requirementsParamOf(Consumer<ChatClient.PromptSystemSpec> system) {
        ChatClient.PromptSystemSpec spec = mock(ChatClient.PromptSystemSpec.class);
        ArgumentCaptor<Object> list = ArgumentCaptor.forClass(Object.class);
        system.accept(spec);
        verify(spec).param(eq("requirements"), list.capture());

        return list.getValue();
    }

    private void answerAboutFiles(String answer) {
        nameChat();

        when(fileChatClient.prompt().system(any(Consumer.class)).user(any(Consumer.class)).advisors(any(Consumer.class)).stream().chatClientResponse())
                .thenReturn(Flux.just(responseWith(answer)));
    }

    private UUID upload(String name, String text, UploadedFileType type, BiddingEntity bidding) throws IOException {
        UUID id = upload(name, text);
        UploadedFileEntity file = entityManager.find(UploadedFileEntity.class, id);
        file.setType(type);
        file.setBidding(bidding);
        entityManager.flush();

        return id;
    }

    private BiddingEntity biddingOf(String number) {
        return biddingOf(number, "SAAE de Linhares");
    }

    private BiddingEntity biddingOf(String number, String agency) {
        BiddingEntity bidding = new BiddingEntity();
        bidding.setAgencyName(agency);
        bidding.setNumber(number);
        bidding.setYear(2026);
        entityManager.persist(bidding);

        return bidding;
    }

    private UUID biddingIdOf(UUID fileId) {
        entityManager.flush();
        entityManager.clear();
        BiddingEntity bidding = entityManager.find(UploadedFileEntity.class, fileId).getBidding();

        return bidding == null ? null : bidding.getId();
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

        @Bean
        Clock clock() {
            return Clock.systemDefaultZone();
        }

        @Bean
        PromptTemplate missingNoticeTemplate() {
            return new PromptTemplate(new ClassPathResource("ai/prompts/missing-notice.st"));
        }

        @Bean
        PromptTemplate missingFileTemplate() {
            return new PromptTemplate(new ClassPathResource("ai/prompts/missing-file.st"));
        }

        @Bean
        PromptTemplate biddingChoiceTemplate() {
            return new PromptTemplate(new ClassPathResource("ai/prompts/bidding-choice.st"));
        }

    }

}

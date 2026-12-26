package com.chatbot.licita.domains.assistant.tools;

import com.chatbot.licita.configs.ai.FileExcerptProperties;
import com.chatbot.licita.domains.bidding.BiddingEntity;
import com.chatbot.licita.domains.bidding.BiddingService;
import com.chatbot.licita.domains.bidding.similar.SimilarBiddingDescription;
import com.chatbot.licita.domains.bidding.similar.SimilarBiddingFinder;
import com.chatbot.licita.domains.biddingresult.BiddingOutcome;
import com.chatbot.licita.domains.biddingresult.BiddingOutcomeDescription;
import com.chatbot.licita.domains.biddingresult.BiddingResultEntity;
import com.chatbot.licita.domains.biddingresult.BiddingResultService;
import com.chatbot.licita.domains.biddingresult.OutcomeStatus;
import com.chatbot.licita.domains.biddingresult.subagent.PncpSubagent;
import com.chatbot.licita.domains.challenge.ChallengeDeadline;
import com.chatbot.licita.domains.challenge.ChallengeMaterial;
import com.chatbot.licita.domains.challenge.ChallengePreparer;
import com.chatbot.licita.domains.challenge.ChallengeType;
import com.chatbot.licita.domains.chat.ChatEntity;
import com.chatbot.licita.domains.chat.ChatRequestContext;
import com.chatbot.licita.domains.clause.ClauseEntity;
import com.chatbot.licita.domains.clause.ClauseService;
import com.chatbot.licita.domains.clause.ClauseTopic;
import com.chatbot.licita.domains.clause.RiskLevel;
import com.chatbot.licita.domains.collectiveagreement.CollectiveAgreementService;
import com.chatbot.licita.domains.company.CompanyProfileService;
import com.chatbot.licita.domains.compliance.ComplianceService;
import com.chatbot.licita.domains.compliance.ComplianceSituation;
import com.chatbot.licita.domains.compliance.ReadComparisons;
import com.chatbot.licita.domains.compliance.ReferenceDates;
import com.chatbot.licita.domains.compliance.RequirementComparer;
import com.chatbot.licita.domains.costsheet.CostSheetDescription;
import com.chatbot.licita.domains.costsheet.CostSheetReader;
import com.chatbot.licita.domains.costsheet.CostSheetService;
import com.chatbot.licita.domains.inconsistency.InconsistencyEntity;
import com.chatbot.licita.domains.inconsistency.InconsistencyService;
import com.chatbot.licita.domains.message.MessageEntity;
import com.chatbot.licita.domains.message.MessageSender;
import com.chatbot.licita.domains.requirement.ProofMoment;
import com.chatbot.licita.domains.requirement.ReadRequirements;
import com.chatbot.licita.domains.requirement.RequirementCategory;
import com.chatbot.licita.domains.requirement.RequirementReader;
import com.chatbot.licita.domains.requirement.RequirementService;
import com.chatbot.licita.domains.uploadedfile.PdfReader;
import com.chatbot.licita.domains.uploadedfile.SignatureDate;
import com.chatbot.licita.domains.uploadedfile.TestPdf;
import com.chatbot.licita.domains.uploadedfile.UploadedFileEntity;
import com.chatbot.licita.domains.uploadedfile.UploadedFileService;
import com.chatbot.licita.domains.uploadedfile.UploadedFileType;
import com.chatbot.licita.domains.uploadedfile.chunk.ChunkFormatter;
import com.chatbot.licita.domains.uploadedfile.chunk.FileChunkIndex;
import com.chatbot.licita.domains.uploadedfile.chunk.PageReference;
import com.chatbot.licita.domains.uploadedfile.identification.FileIdentifier;
import com.chatbot.licita.domains.uploadedfile.identification.TermsMatcher;
import com.chatbot.licita.evals.EvalDatabase;
import com.chatbot.licita.mappers.BiddingMapperImpl;
import com.chatbot.licita.mappers.UploadedFileMapperImpl;
import com.chatbot.licita.rag.CitationParser;
import com.chatbot.licita.rag.LegalReferences;
import com.chatbot.licita.rag.MultiQueryRetriever;
import com.chatbot.licita.rag.SourceFormatter;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.document.Document;
import org.springframework.ai.support.ToolCallbacks;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@DataJpaTest
@EnableConfigurationProperties(FileExcerptProperties.class)
@Testcontainers
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({
        LawTool.class, FileSearchTool.class, RequirementTool.class, ComplianceTool.class, TeamTool.class, ClauseTool.class,
        InconsistencyTool.class, CompanyTool.class, CostTools.class, PncpTool.class, SimilarBiddingTools.class, ChallengeTool.class,
        SourceFormatter.class, LegalReferences.class, CitationParser.class, ChunkFormatter.class, RequirementService.class, ComplianceService.class, ReferenceDates.class,
        CompanyProfileService.class, CollectiveAgreementService.class, BiddingOutcomeDescription.class, SimilarBiddingDescription.class,
        UploadedFileService.class, UploadedFileMapperImpl.class, BiddingMapperImpl.class, PdfReader.class, SignatureDate.class,
        CostSheetReader.class, CostSheetService.class, CostSheetDescription.class
})
class AssistantToolsTest {

    private static final String LINHARES = "planilha-linhares-ficticia.xlsx";

    @Container
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(EvalDatabase.PGVECTOR);

    @Autowired
    private LawTool lawTool;

    @Autowired
    private FileSearchTool fileSearchTool;

    @Autowired
    private RequirementTool requirementTool;

    @Autowired
    private ComplianceTool complianceTool;

    @Autowired
    private TeamTool teamTool;

    @Autowired
    private ClauseTool clauseTool;

    @Autowired
    private InconsistencyTool inconsistencyTool;

    @Autowired
    private CompanyTool companyTool;

    @Autowired
    private CostTools costTools;

    @Autowired
    private PncpTool pncpTool;

    @Autowired
    private SimilarBiddingTools similarBiddingTools;

    @Autowired
    private ChallengeTool challengeTool;

    @Autowired
    private UploadedFileService uploadedFileService;

    @Autowired
    private EntityManager entityManager;

    @MockitoBean
    private MultiQueryRetriever multiQueryRetriever;

    @MockitoBean
    private FileChunkIndex fileChunkIndex;

    @MockitoBean
    private FileIdentifier fileIdentifier;

    @MockitoBean
    private BiddingService biddingService;

    @MockitoBean
    private TermsMatcher termsMatcher;

    @MockitoBean
    private RequirementReader requirementReader;

    @MockitoBean
    private RequirementComparer requirementComparer;

    @MockitoBean
    private ClauseService clauseService;

    @MockitoBean
    private InconsistencyService inconsistencyService;

    @MockitoBean
    private BiddingResultService biddingResultService;

    @MockitoBean
    private PncpSubagent pncpSubagent;

    @MockitoBean
    private SimilarBiddingFinder similarBiddingFinder;

    @MockitoBean
    private ChallengePreparer challengePreparer;

    private final ChatRequestContext chatRequest = new ChatRequestContext("pergunta");
    private final ToolContext toolContext = new ToolContext(chatRequest.toToolContext());
    private ChatEntity chat;

    @DynamicPropertySource
    static void connection(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @BeforeEach
    void openChat() {
        chat = new ChatEntity();
        chat.setTitle("Licitação");
        entityManager.persist(chat);
        chatRequest.setChatId(chat.getId());
    }

    @Test
    void searchesTheLawWithTheQuestionOfTheModel() {
        Document article = new Document("Art. 164. Prazo de 3 dias úteis.");
        when(multiQueryRetriever.retrieve("Qual o prazo para impugnar o edital?")).thenReturn(List.of(article));

        assertThat(lawTool.searchLaw("Qual o prazo para impugnar o edital?", toolContext)).contains("Prazo de 3 dias úteis.");
        assertThat(chatRequest.getDocuments()).containsExactly(article);
    }

    @Test
    void tellsWhenTheLawHasNothingAboutTheQuestion() {
        assertThat(lawTool.searchLaw("Qual a capital da França?", toolContext))
                .isEqualTo("Nenhum trecho sobre isso foi localizado na base de legislação.");
    }

    @Test
    void searchesOnlyTheFilesOfTheChosenBidding() throws IOException {
        UUID linhares = upload("edital-linhares.pdf", biddingOf("5", "SAAE de Linhares"));
        UUID senate = upload("edital-senado.pdf", biddingOf("90066", "Senado Federal"));
        send(linhares, senate);
        Document excerpt = new Document("Vigência de 12 meses.", new PageReference("edital-senado.pdf", "edital", 9).toMetadata());
        when(fileChunkIndex.search("vigência", List.of(senate), 12)).thenReturn(List.of(excerpt));

        assertThat(fileSearchTool.searchFiles(2, "vigência", toolContext)).contains("edital, p. 9").contains("Vigência de 12 meses.");
        assertThat(chatRequest.getFilePages()).containsExactly(excerpt);
        assertThat(chatRequest.getBiddings()).extracting(BiddingEntity::getAgencyName).containsExactly("Senado Federal");
    }

    @Test
    void tellsWhenTheBiddingIsNotInTheList() {
        String unknown = "Não há certame com esse número na lista de certames da conversa.";

        assertThat(fileSearchTool.searchFiles(1, "vigência", toolContext)).isEqualTo(unknown);
        assertThat(complianceTool.checkCompliance(0, toolContext)).isEqualTo(unknown);
        assertThat(chatRequest.getBiddings()).isEmpty();
    }

    @Test
    void listsTheRequirementsReadingTheFilesOnce() throws IOException {
        sendNotice();
        when(requirementReader.read(anyList())).thenReturn(new ReadRequirements(List.of(
                new ReadRequirements.ReadRequirement("edital", RequirementCategory.TECHNICAL, "Atestado de 60 licenças.", 13),
                new ReadRequirements.ReadRequirement("edital", RequirementCategory.TAX_AND_LABOR, "Regularidade com o FGTS.", 11)
        ), List.of()));

        String first = requirementTool.listRequirements(1, toolContext);
        String second = requirementTool.listRequirements(1, toolContext);

        assertThat(first).isEqualTo(second).isEqualTo("""
                ## Habilitação fiscal, social e trabalhista
                - Regularidade com o FGTS. (edital, p. 11)

                ## Qualificação técnica
                - Atestado de 60 licenças. (edital, p. 13)""");
        verify(requirementReader, times(1)).read(anyList());
    }

    @Test
    void checksWhetherTheCompanyMeetsTheRequirements() throws IOException {
        sendNotice();
        when(requirementReader.read(anyList())).thenReturn(new ReadRequirements(List.of(
                new ReadRequirements.ReadRequirement("edital", RequirementCategory.TAX_AND_LABOR, "Regularidade com a Fazenda Municipal.", 12),
                new ReadRequirements.ReadRequirement("edital", RequirementCategory.DECLARATIONS, "Declaração de que não emprega menor.", 3)
        ), List.of()));
        when(requirementComparer.compare(anyString(), anyString(), anyList())).thenReturn(new ReadComparisons(List.of(
                new ReadComparisons.ReadComparison(1, ComplianceSituation.RESOLVABLE, "A certidão municipal venceu.")
        )));
        String today = LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));

        assertThat(complianceTool.checkCompliance(1, toolContext)).isEqualTo("""
                O certame não informa a data da sessão. Conferi a validade das certidões com a data de hoje, %s.

                ## Contagem
                - Pendência resolvível: 1
                - Só declarar ou não se aplica: 1

                ## Pendência resolvível
                - Regularidade com a Fazenda Municipal. Motivo: A certidão municipal venceu. (edital, p. 12)""".formatted(today));
        verify(requirementComparer).compare(anyString(),
                argThat(profile -> profile.startsWith("Data da conferência: " + today)),
                argThat(requirements -> requirements.size() == 1));
    }

    @Test
    void listsTheTeamWithTheCostSheetOfTheSameBidding() throws IOException {
        BiddingEntity bidding = biddingOf("5", "SAAE de Linhares");
        send(upload("edital.pdf", bidding), uploadCostSheet(LINHARES, bidding));
        askForAnalyst();

        assertThat(teamTool.listTeam(1, toolContext)).isEqualTo("""
                Profissionais exigidos:
                ## Analista-desenvolvedor (edital, p. 63)
                - Quantidade: 2
                - Qualificações: Superior em TI.
                - Quando comprovar: Na contratação

                Cargos da nossa planilha de custos:
                - Analista de suporte (parcial): quantidade 1, jornada de 8 horas por semana""");
        assertThat(chatRequest.getCostSheets()).containsExactly(LINHARES);
    }

    @Test
    void ignoresTheCostSheetOfAnotherBidding() throws IOException {
        send(upload("edital.pdf", biddingOf("77", "SAAE de Linhares")), uploadCostSheet(LINHARES, null));
        askForAnalyst();

        assertThat(teamTool.listTeam(1, toolContext)).endsWith("nenhuma planilha deste certame foi enviada");
        assertThat(chatRequest.getCostSheets()).isEmpty();
    }

    @Test
    void groupsTheClausesByRisk() throws IOException {
        sendNotice();
        when(clauseService.clausesOf(any())).thenReturn(List.of(
                clause(ClauseTopic.PAYMENT, "Pagamento em 30 dias.", 28, RiskLevel.NORMAL, "Dentro de 30 dias.", null),
                clause(ClauseTopic.PENALTIES, "Mora de 0,5% ao dia.", 31, RiskLevel.HEAVY, "Passa de 0,33% ao dia.", null),
                clause(ClauseTopic.CONTRACT_GUARANTEE, "Garantia de 10%.", 32, RiskLevel.ILLEGAL_SIGN, "Passa do limite de 5%.", "Lei 13.303/2016, art. 70, § 2º")
        ));

        assertThat(clauseTool.listClauses(1, toolContext)).isEqualTo("""
                ## Com indício de ilegalidade
                - Garantia contratual (edital, p. 32): Garantia de 10%. Motivo: Passa do limite de 5%. Fundamento: Lei 13.303/2016, art. 70, § 2º.

                ## Pesadas
                - Multas e sanções (edital, p. 31): Mora de 0,5% ao dia. Motivo: Passa de 0,33% ao dia.

                ## Normais
                - Prazo de pagamento (edital, p. 28): Pagamento em 30 dias. Motivo: Dentro de 30 dias.

                ## Temas não tratados nos arquivos
                Glosas e níveis de serviço, Reajuste, Rescisão, Prazos de início e entrega, Responsabilidades e obrigações pesadas""");
        assertThat(chatRequest.getFilePages()).hasSize(3);
    }

    @Test
    void listsBothSidesOfAnInconsistency() throws IOException {
        sendNotice();
        InconsistencyEntity inconsistency = new InconsistencyEntity();
        inconsistency.setUploadedFile(notice());
        inconsistency.setPage(35);
        inconsistency.setExcerpt("11.1. Não haverá garantia.");
        inconsistency.setOtherUploadedFile(notice());
        inconsistency.setOtherPage(61);
        inconsistency.setOtherExcerpt("18.1. Garantia de 3%.");
        inconsistency.setDescription("O TR dispensa a garantia e a minuta exige 3%.");
        inconsistency.setProposalEffect("Muda o custo da proposta.");
        when(inconsistencyService.inconsistenciesOf(any())).thenReturn(List.of(inconsistency));

        assertThat(inconsistencyTool.listInconsistencies(1, toolContext)).isEqualTo("""
                ## O TR dispensa a garantia e a minuta exige 3%.
                - Trecho (edital, p. 35): 11.1. Não haverá garantia.
                - Outro trecho (edital, p. 61): 18.1. Garantia de 3%.
                - Efeito na proposta: Muda o custo da proposta.""");
        assertThat(chatRequest.getFilePages()).hasSize(2);
    }

    @Test
    void tellsWhenNothingWasFoundInTheFiles() throws IOException {
        sendNotice();
        when(requirementReader.read(anyList())).thenReturn(new ReadRequirements(List.of(), List.of()));

        assertThat(requirementTool.listRequirements(1, toolContext)).isEqualTo("Nenhum requisito de participação foi encontrado nos arquivos enviados.");
        assertThat(teamTool.listTeam(1, toolContext)).isEqualTo("Nenhuma exigência de profissionais foi encontrada nos arquivos enviados.");
        assertThat(clauseTool.listClauses(1, toolContext)).isEqualTo("Nenhuma cláusula de custo ou risco foi encontrada nos arquivos enviados.");
        assertThat(inconsistencyTool.listInconsistencies(1, toolContext))
                .isEqualTo("Nenhuma inconsistência que afete a proposta foi encontrada nos arquivos enviados.");
    }

    @Test
    void readsOnlyTheSubjectsOfTheCompanyProfileAskedByTheModel() {
        ToolCallback readCompanyProfile = ToolCallbacks.from(companyTool)[0];

        assertThat(readCompanyProfile.getToolDefinition().inputSchema())
                .contains("IDENTIFICATION", "FINANCES", "ACTIVITIES", "CERTIFICATES", "ATTESTATIONS");
        assertThat(readCompanyProfile.call("{\"subjects\": [\"CERTIFICATES\", \"FINANCES\"]}", toolContext))
                .contains("Certidões:", "Receita anual")
                .doesNotContain("CNPJ", "CNAEs:", "Atestados");
        assertThat(chatRequest.isUsedCompanyProfile()).isTrue();
    }

    @Test
    void readsTheCostsWithTheBidsAndTheFloors() throws IOException {
        BiddingEntity bidding = biddingOf("5", "SAAE de Linhares");
        bidding.setEstimatedValue(new BigDecimal("72571.00"));
        send(uploadCostSheet(LINHARES, bidding));

        assertThat(costTools.readCosts(toolContext)).startsWith("# Planilha 1\n").contains(
                "- Preço total da proposta: R$ 91.052,91",
                "- Licenças da plataforma: quantidade 60, valor unitário R$ 9,37, cobrança mensal, total no contrato R$ 20.239,20",
                "jornada de 8 horas por semana, salário R$ 487,35",
                "  - Atividade técnica de suporte de help desk: piso de R$ 500,00 para 8 horas, salário R$ 12,65 abaixo",
                """
                Lances para todo o contrato:
                - Menor lance em alocação de mão de obra (lucro mínimo de 7,00%): R$ 82.417,19, R$ 9.846,19 acima do valor estimado
                - Menor lance em projeto de software (lucro mínimo de 15,00%): R$ 91.052,91, R$ 18.481,91 acima do valor estimado
                - Ponto de equilíbrio (lucro zero): R$ 76.101,70, R$ 3.530,70 acima do valor estimado
                - Preço atual da proposta: R$ 91.052,91, R$ 18.481,91 acima do valor estimado
                - Valor estimado no edital: R$ 72.571,00; nesse preço, prejuízo de R$ 3.225,29 (4,44% do preço)""");
        assertThat(chatRequest.getCostSheets()).containsExactly(LINHARES);
        assertThat(chatRequest.getCollectiveAgreement()).isEqualTo("Sindpd-SP/Seprosp 2026/2027");
        assertThat(chatRequest.getBiddings()).containsExactly(bidding);
    }

    @Test
    void pointsOutTheBidsBelowHalfOfTheEstimatedValue() throws IOException {
        BiddingEntity bidding = biddingOf("5", "SAAE de Linhares");
        bidding.setEstimatedValue(new BigDecimal("180000.00"));
        send(uploadCostSheet(LINHARES, bidding));

        assertThat(costTools.readCosts(toolContext)).contains(
                "R$ 82.417,19, R$ 97.582,81 abaixo do valor estimado e abaixo da metade dele",
                "R$ 91.052,91, R$ 88.947,09 abaixo do valor estimado\n",
                "nesse preço, lucro de R$ 94.911,10 (52,73% do preço)"
        );
    }

    @Test
    void ignoresTheEstimatedValueWrittenInTheCostSheet() throws IOException {
        send(uploadCostSheet("modelo-planilha-custos.xlsx", null));

        assertThat(costTools.readCosts(toolContext))
                .contains("- Preço atual da proposta: R$ 214.086,07\n- Valor estimado no edital: não informado")
                .doesNotContain("do valor estimado");
    }

    @Test
    void simulatesABidAndABidWithProfit() throws IOException {
        send(uploadCostSheet(LINHARES, null));

        assertThat(costTools.simulateBid(new BigDecimal("80000"), toolContext)).contains("R$ 3.561,10");
        assertThat(costTools.bidWithProfit(new BigDecimal("7"), toolContext)).contains("R$ 82.417,19");
    }

    @Test
    void simulatesTheCostSheetWithAnotherTeam() throws IOException {
        UUID costSheet = uploadCostSheet(LINHARES, null);
        send(costSheet);

        String simulation = costTools.simulateTeam(1, List.of(new RoleQuantity("Analista de suporte (parcial)", 0)), toolContext);

        assertThat(simulation).contains(
                "- Analista de suporte (parcial): quantidade 0",
                "Preço da proposta sem a mudança: R$ 91.052,91",
                "- Preço da proposta com a mudança: ");
        assertThat(costTools.readCosts(toolContext)).contains("- Preço total da proposta: R$ 91.052,91");
    }

    @Test
    void tellsWhichRolesTheCostSheetHas() throws IOException {
        send(uploadCostSheet(LINHARES, null));

        assertThat(costTools.simulateTeam(1, List.of(new RoleQuantity("Gerente", 1)), toolContext))
                .isEqualTo("Há cargo que não está na planilha. Os cargos dela são: Analista de suporte (parcial).");
    }

    @Test
    void bringsTheFloorsEvenWithoutACostSheet() {
        assertThat(costTools.readCosts(toolContext))
                .startsWith("Nenhuma planilha de custos foi enviada nesta conversa.")
                .contains("2.500,00");
        assertThat(costTools.simulateBid(BigDecimal.TEN, toolContext)).isEqualTo("Nenhuma planilha de custos foi enviada nesta conversa.");
    }

    @Test
    void findsTheResultOfABiddingOfTheChat() throws IOException {
        BiddingEntity bidding = biddingOf("5", "SAAE de Linhares");
        bidding.setPncpNumber("27834977000160-1-000024/2026");
        send(upload("edital.pdf", bidding));
        when(biddingResultService.outcomeOf(any(BiddingEntity.class))).thenReturn(BiddingOutcome.published(List.of(resultOf(bidding))));

        assertThat(pncpTool.searchPncp("Quem venceu?", 1, toolContext)).contains("- MONITCALL (CNPJ 03.063.803/0001-83): total R$ 46.680,00");
        assertThat(chatRequest.getPncpNumbers()).containsExactly("27834977000160-1-000024/2026");
    }

    @Test
    void explainsWhenThereIsNoWinnerYet() throws IOException {
        sendNotice();
        when(biddingResultService.outcomeOf(any(BiddingEntity.class))).thenReturn(BiddingOutcome.without(OutcomeStatus.WITHOUT_WINNER));

        assertThat(pncpTool.searchPncp("Quem venceu?", 1, toolContext)).endsWith("O certame está no PNCP, mas ainda não há vencedor publicado.");
        assertThat(chatRequest.getPncpNumbers()).isEmpty();
    }

    @Test
    void asksTheSubagentAboutABiddingOutsideTheChat() {
        when(pncpSubagent.consult(chatRequest, "Pregão 5/2026 do SAAE de Linhares")).thenReturn("O certame ainda não foi entregue: falta o estado.");

        assertThat(pncpTool.searchPncp("Pregão 5/2026 do SAAE de Linhares", null, toolContext)).isEqualTo("O certame ainda não foi entregue: falta o estado.");
        verifyNoInteractions(biddingResultService);
    }

    @Test
    void doesNotAskTheSubagentAboutABiddingOfTheChat() throws IOException {
        sendNotice();
        when(biddingResultService.outcomeOf(any(BiddingEntity.class))).thenReturn(BiddingOutcome.without(OutcomeStatus.NOT_FOUND));

        assertThat(pncpTool.searchPncp("Quem venceu?", 1, toolContext)).contains(OutcomeStatus.NOT_FOUND.getDescription());
        assertThat(pncpTool.searchPncp("Quem venceu?", 9, toolContext)).isEqualTo(AssistantTool.UNKNOWN_BIDDING);
        verifyNoInteractions(pncpSubagent);
    }

    @Test
    void findsBiddingsOfASubject() {
        BiddingEntity security = biddingOf("7", "INSS");
        security.setObject("Vigilância armada");
        security.setPncpNumber("29979036000140-1-000007/2026");
        when(similarBiddingFinder.find("vigilância", List.of())).thenReturn(List.of(security));

        assertThat(similarBiddingTools.findBiddingsAbout("vigilância", toolContext)).isEqualTo("""
                - Certame 7/2026 - INSS
                  Objeto: Vigilância armada
                  Valor estimado: não está na base
                  Vencedores: não estão na base""");
        assertThat(chatRequest.getPncpNumbers()).containsExactly("29979036000140-1-000007/2026");
    }

    @Test
    void findsBiddingsLikeTheOneOfTheChat() throws IOException {
        BiddingEntity bidding = biddingOf("5", "SAAE de Linhares");
        bidding.setObject("Software de atendimento");
        send(upload("edital.pdf", bidding));

        similarBiddingTools.findBiddingsLike(1, toolContext);

        verify(similarBiddingFinder).find("Software de atendimento", List.of(bidding.getId()));
    }

    @Test
    void preparesThePetitionWithThePagesItCanCite() throws IOException {
        sendNotice();
        Document penalty = new Document("Multa de 50%", new PageReference("edital.pdf", "edital", 31).toMetadata());
        PageReference deadline = new PageReference("edital.pdf", "edital", 14);
        when(challengePreparer.prepare(any(), eq(ChallengeType.IMPUGNATION), eq("multa de 50%"))).thenReturn(new ChallengeMaterial(
                ChallengeType.IMPUGNATION, "- Multa de 50% (edital, p. 31)", List.of(penalty), List.of(),
                new ChallengeDeadline(null, deadline, "Prazo de 3 dias úteis (edital, p. 14).")));

        assertThat(challengeTool.prepareChallenge(1, ChallengeType.IMPUGNATION, "multa de 50%", toolContext))
                .contains("Prazo e envio: Prazo de 3 dias úteis (edital, p. 14).", "- Multa de 50% (edital, p. 31)");
        assertThat(chatRequest.getFilePages()).extracting(PageReference::of).extracting(PageReference::page).containsExactly(31, 14);
        assertThat(chatRequest.isUsedCompanyProfile()).isTrue();
    }

    private void askForAnalyst() {
        when(requirementReader.read(anyList())).thenReturn(new ReadRequirements(List.of(), List.of(
                new ReadRequirements.ReadTeamRole("edital", "Analista-desenvolvedor", "2", "Superior em TI.", ProofMoment.CONTRACT, 63)
        )));
    }

    private void sendNotice() throws IOException {
        send(upload("edital.pdf", biddingOf("5", "SAAE de Linhares")));
    }

    private void send(UUID... fileIds) {
        MessageEntity message = new MessageEntity();
        message.setChat(chat);
        message.setSender(MessageSender.USER);
        message.setContent("arquivos");

        for (UUID fileId : fileIds) {
            message.getFiles().add(entityManager.find(UploadedFileEntity.class, fileId));
        }

        entityManager.persist(message);
        entityManager.flush();
        chatRequest.setAvailableBiddings(uploadedFileService.biddingsInChat(chat.getId()));
    }

    private UUID upload(String name, BiddingEntity bidding) throws IOException {
        UUID id = uploadedFileService.upload(name, TestPdf.withPages(name)).id();
        UploadedFileEntity file = entityManager.find(UploadedFileEntity.class, id);
        file.setType(UploadedFileType.NOTICE);
        file.setBidding(bidding);

        return id;
    }

    private UUID uploadCostSheet(String name, BiddingEntity bidding) throws IOException {
        UUID id = uploadedFileService.upload(name, new ClassPathResource("evals/files/" + name).getContentAsByteArray()).id();
        entityManager.find(UploadedFileEntity.class, id).setBidding(bidding);

        return id;
    }

    private BiddingEntity biddingOf(String number, String agency) {
        BiddingEntity bidding = new BiddingEntity();
        bidding.setAgencyName(agency);
        bidding.setNumber(number);
        bidding.setYear(2026);
        entityManager.persist(bidding);

        return bidding;
    }

    private BiddingResultEntity resultOf(BiddingEntity bidding) {
        BiddingResultEntity result = new BiddingResultEntity();
        result.setBidding(bidding);
        result.setItemNumber(1);
        result.setItemDescription("Licenças");
        result.setWinnerName("MONITCALL");
        result.setWinnerDocument("03063803000183");
        result.setQuantity(BigDecimal.ONE);
        result.setUnitPrice(new BigDecimal("46680"));
        result.setTotalPrice(new BigDecimal("46680"));
        result.setResultDate(LocalDate.of(2026, 8, 10));

        return result;
    }

    private ClauseEntity clause(ClauseTopic topic, String description, int page, RiskLevel riskLevel, String reason, String legalBasis) {
        ClauseEntity clause = new ClauseEntity();
        clause.setUploadedFile(notice());
        clause.setTopic(topic);
        clause.setDescription(description);
        clause.setPage(page);
        clause.setRiskLevel(riskLevel);
        clause.setRiskReason(reason);
        clause.setLegalBasis(legalBasis);

        return clause;
    }

    private UploadedFileEntity notice() {
        UploadedFileEntity file = new UploadedFileEntity();
        file.setName("edital.pdf");
        file.setType(UploadedFileType.NOTICE);

        return file;
    }

    @TestConfiguration
    static class Today {

        @Bean
        Clock clock() {
            return Clock.systemDefaultZone();
        }

    }

}

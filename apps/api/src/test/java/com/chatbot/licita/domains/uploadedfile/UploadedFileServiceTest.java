package com.chatbot.licita.domains.uploadedfile;

import com.chatbot.licita.configs.ai.FileExcerptProperties;
import com.chatbot.licita.configs.time.ClockConfig;
import com.chatbot.licita.domains.bidding.BiddingIndex;
import com.chatbot.licita.domains.bidding.BiddingService;
import com.chatbot.licita.domains.collectiveagreement.CollectiveAgreementService;
import com.chatbot.licita.domains.company.CompanyProfileService;
import com.chatbot.licita.domains.costsheet.CostSheetDescription;
import com.chatbot.licita.domains.costsheet.CostSheetEntity;
import com.chatbot.licita.domains.costsheet.CostSheetReader;
import com.chatbot.licita.domains.costsheet.CostSheetRepository;
import com.chatbot.licita.domains.costsheet.CostSheetService;
import com.chatbot.licita.domains.uploadedfile.chunk.FileChunkIndex;
import com.chatbot.licita.domains.uploadedfile.chunk.PageReference;
import com.chatbot.licita.domains.uploadedfile.chunk.PageSplitter;
import com.chatbot.licita.domains.uploadedfile.dtos.UploadedFileResponse;
import com.chatbot.licita.domains.uploadedfile.identification.DocumentStart;
import com.chatbot.licita.domains.uploadedfile.identification.ExtractedBidding;
import com.chatbot.licita.domains.uploadedfile.identification.FileIdentifier;
import com.chatbot.licita.domains.uploadedfile.identification.IdentificationModel;
import com.chatbot.licita.domains.uploadedfile.identification.TermsMatcher;
import com.chatbot.licita.evals.EvalDatabase;
import com.chatbot.licita.exceptions.FileIdentificationException;
import com.chatbot.licita.mappers.BiddingMapperImpl;
import com.chatbot.licita.mappers.UploadedFileMapperImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DataJpaTest(properties = "ai.file-excerpt.max-characters=20")
@EnableConfigurationProperties(FileExcerptProperties.class)
@Testcontainers
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({
        UploadedFileService.class, UploadedFileMapperImpl.class, PdfReader.class, FileIdentifier.class, TermsMatcher.class,
        BiddingService.class, BiddingIndex.class, BiddingMapperImpl.class, FileChunkIndex.class, PageSplitter.class, SignatureDate.class,
        CostSheetReader.class, CostSheetService.class, CostSheetDescription.class, CollectiveAgreementService.class, CompanyProfileService.class, ClockConfig.class
})
class UploadedFileServiceTest {

    @Container
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(EvalDatabase.PGVECTOR);

    @Autowired
    private UploadedFileService uploadedFileService;

    @Autowired
    private UploadedFileRepository uploadedFileRepository;

    @Autowired
    private CostSheetRepository costSheetRepository;

    @Autowired
    private CostSheetService costSheetService;

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private FileChunkIndex fileChunkIndex;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoSpyBean
    private PdfReader pdfReader;

    @MockitoBean
    private IdentificationModel identificationModel;

    @MockitoBean
    private EmbeddingModel embeddingModel;

    @DynamicPropertySource
    static void connection(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @BeforeEach
    void identifiesNothingByDefault() {
        when(identificationModel.findDocumentStart(any())).thenReturn(new DocumentStart(0, 0));
    }

    @BeforeEach
    void embedsAnyText() {
        when(embeddingModel.embed(anyList())).thenAnswer(call -> call.<List<String>>getArgument(0)
                .stream()
                .map(text -> embeddingOf(text.length()))
                .toList());
        when(embeddingModel.embed(anyString())).thenReturn(embeddingOf(1));
    }

    @Test
    void savesChunksLinkedToTheirPages() throws IOException {
        uploadedFileService.upload("edital.pdf", TestPdf.withPages("Edital", "", "Anexo I"));

        assertThat(jdbcTemplate.queryForList("""
                SELECT page.page_number || ': ' || chunk.content || ' ' || (chunk.embedding::real[])[1]
                FROM uploaded_file_chunks chunk
                JOIN uploaded_file_pages page ON page.id = chunk.uploaded_file_page_id
                ORDER BY page.page_number
                """, String.class))
                .containsExactly("1: Edital 6", "3: Anexo I 7");
    }

    @Test
    void findsClosestChunksOnlyInTheGivenFiles() throws IOException {
        UUID notice = uploadedFileService.upload("edital.pdf", TestPdf.withPages("Edital", "Anexo I")).id();
        uploadedFileService.upload("outro.pdf", TestPdf.withPages("Multas")).id();
        when(embeddingModel.embed("Multas")).thenReturn(embeddingOf(1, 0));
        jdbcTemplate.update("UPDATE uploaded_file_chunks SET embedding = ?::vector WHERE content = 'Edital'", vectorOf(0, 1));

        List<Document> chunks = fileChunkIndex.search("Multas", List.of(notice), 5);

        assertThat(chunks).extracting(Document::getText).containsExactly("Anexo I", "Edital");
        assertThat(PageReference.of(chunks.get(0))).isEqualTo(new PageReference("edital.pdf", "arquivo", 2));
    }

    @Test
    void createsChunksOnlyOnce() throws IOException {
        byte[] content = TestPdf.withPages("Edital");

        uploadedFileService.upload("edital.pdf", content);
        uploadedFileService.upload("edital.pdf", content);

        assertThat(chunkCount()).isEqualTo(1);
        verify(embeddingModel, times(1)).embed(anyList());
    }

    @Test
    void createsChunksForFileSavedWithoutThem() throws IOException {
        byte[] content = TestPdf.withPages("Edital");
        uploadedFileService.upload("edital.pdf", content);
        jdbcTemplate.update("DELETE FROM uploaded_file_chunks");

        uploadedFileService.upload("edital.pdf", content);

        assertThat(chunkCount()).isEqualTo(1);
        verify(pdfReader, times(1)).read(any());
    }

    @Test
    void deletesChunksWithTheFile() throws IOException {
        uploadedFileService.upload("edital.pdf", TestPdf.withPages("Edital"));

        jdbcTemplate.update("DELETE FROM uploaded_files");

        assertThat(chunkCount()).isZero();
    }

    @Test
    void savesTextByPageAndReportsEmptyPages() throws IOException {
        UploadedFileResponse response = uploadedFileService.upload("edital.pdf", TestPdf.withPages("Edital", "", "Anexo I"));
        uploadedFileRepository.flush();

        assertThat(response.pageCount()).isEqualTo(3);
        assertThat(response.emptyPages()).containsExactly(2);
        assertThat(jdbcTemplate.queryForList("SELECT content FROM uploaded_file_pages ORDER BY page_number", String.class))
                .containsExactly("Edital", "", "Anexo I");
    }

    @Test
    void reusesFileWithSameContentWithoutReadingItAgain() throws IOException {
        byte[] content = TestPdf.withPages("Edital");

        UploadedFileResponse first = uploadedFileService.upload("edital.pdf", content);
        UploadedFileResponse second = uploadedFileService.upload("copia-do-edital.pdf", content);

        assertThat(second).isEqualTo(first);
        assertThat(uploadedFileRepository.count()).isEqualTo(1);
        verify(pdfReader, times(1)).read(any());
    }

    @Test
    void joinsPagesInExcerptUpToTheLimit() throws IOException {
        UUID notice = uploadedFileService.upload("edital.pdf", TestPdf.withPages("Edital 10/2026", "Objeto: suporte")).id();

        assertThat(uploadedFileService.excerptOf(Set.of(notice))).isEqualTo("Arquivo: edital.pdf\nEdital 10/2026\nObjet");
    }

    @Test
    void sharesTheExcerptLimitBetweenFiles() throws IOException {
        UUID notice = uploadedFileService.upload("edital.pdf", TestPdf.withPages("Edital 10/2026")).id();
        UUID terms = uploadedFileService.upload("termo.pdf", TestPdf.withPages("Termo de Referência")).id();

        assertThat(uploadedFileService.excerptOf(Set.of(notice, terms)))
                .contains("Arquivo: edital.pdf\nEdital 10/")
                .contains("Arquivo: termo.pdf\nTermo de R")
                .doesNotContain("2026", "Referência");
    }

    @Test
    void groupsNoticeAndTermsOfSameBidding() throws IOException {
        UploadedFileResponse notice = uploadNotice("05");
        UploadedFileResponse terms = uploadTerms("5", "");

        assertThat(notice.type()).isEqualTo(UploadedFileType.NOTICE);
        assertThat(terms.type()).isEqualTo(UploadedFileType.TERMS_OF_REFERENCE);
        assertThat(terms.bidding()).isEqualTo(notice.bidding());
    }

    @Test
    void identifiesFileSavedWithoutType() throws IOException {
        byte[] content = TestPdf.withPages("Edital 5");
        uploadedFileService.upload("edital.pdf", content);
        identifyAs(new DocumentStart(1, 0), "5", "");

        UploadedFileResponse response = uploadedFileService.upload("edital.pdf", content);

        assertThat(response.type()).isEqualTo(UploadedFileType.NOTICE);
        assertThat(response.bidding().number()).isEqualTo("5");
        verify(pdfReader, times(1)).read(any());
    }

    @Test
    void doesNotSaveFileWhenIdentificationFails() throws IOException {
        byte[] content = TestPdf.withPages("Edital");
        when(identificationModel.findDocumentStart(any())).thenThrow(new FileIdentificationException("falhou", null));

        assertThatThrownBy(() -> uploadedFileService.upload("edital.pdf", content))
                .isInstanceOf(FileIdentificationException.class);
        assertThat(uploadedFileRepository.count()).isZero();
    }

    @Test
    void leavesTermsWithoutNumberOrProcessWithoutBidding() throws IOException {
        uploadNotice("5");

        UploadedFileResponse terms = uploadTerms("", "");

        assertThat(terms.type()).isEqualTo(UploadedFileType.TERMS_OF_REFERENCE);
        assertThat(terms.bidding()).isNull();
    }

    @Test
    void savesTheSignatureDateAndTheCreationDateOfThePdf() throws IOException {
        Instant creation = Instant.parse("2026-03-20T14:12:40Z");

        UUID notice = uploadedFileService.upload("edital.pdf", TestPdf.createdAt(creation, "Edital", "Linhares-ES, 20 de março de 2026.")).id();

        UploadedFileEntity saved = uploadedFileRepository.findById(notice).orElseThrow();
        assertThat(saved.getPublishedOn()).isEqualTo(LocalDate.of(2026, 3, 20));
        assertThat(saved.getPdfCreatedAt()).isEqualTo(creation);
    }

    @Test
    void searchesOnlyTheNewestNoticeAndTermsOfEachBidding() throws IOException {
        UUID retified = uploadNotice("5", "Linhares-ES, 02 de abril de 2026.");
        UUID original = uploadNotice("5", "Linhares-ES, 20 de março de 2026.");
        UUID terms = uploadTerms("5", "").id();
        UUID otherBidding = uploadNotice("9", "Vitória-ES, 10 de março de 2026.");
        UUID chatId = chatWith(original, retified, terms, otherBidding);

        List<UUID> searchable = uploadedFileService.biddingsInChat(chatId)
                .stream()
                .flatMap(bidding -> bidding.fileIds().stream())
                .toList();

        assertThat(searchable).containsExactlyInAnyOrder(retified, terms, otherBidding);
    }

    @Test
    void groupsTheFilesOfTheChatByBidding() throws IOException {
        UUID notice = uploadNotice("5", "");
        UUID terms = uploadTerms("5", "").id();
        when(identificationModel.findDocumentStart(any())).thenReturn(new DocumentStart(0, 0));
        UUID unidentified = uploadedFileService.upload("anotacoes.pdf", TestPdf.withPages("Anotações")).id();
        UUID chatId = chatWith(notice, terms, unidentified);

        List<BiddingFiles> biddings = uploadedFileService.biddingsInChat(chatId);

        assertThat(biddings).extracting(BiddingFiles::description)
                .containsExactlyInAnyOrder("Pregão Eletrônico 5/2026 - Prefeitura de Linhares - Suporte", "Arquivo anotacoes.pdf");
        assertThat(biddings).filteredOn(bidding -> bidding.bidding() != null)
                .flatExtracting(BiddingFiles::fileIds)
                .containsExactlyInAnyOrder(notice, terms);
    }

    @Test
    void savesTheCostSheetWithoutChangingItsPrice() throws IOException {
        UploadedFileResponse response = uploadCostSheet("planilha-linhares-ficticia.xlsx");
        entityManager.flush();
        entityManager.clear();

        CostSheetEntity saved = costSheetRepository.findByUploadedFileId(response.id()).orElseThrow();
        assertThat(response.type()).isEqualTo(UploadedFileType.COST_SHEET);
        assertThat(response.pageCount()).isZero();
        assertThat(saved.getRoles()).hasSize(1);
        assertThat(saved.getItems()).hasSize(4);
        assertThat(saved.price()).isEqualByComparingTo("91052.91");
        verify(identificationModel, never()).findDocumentStart(any());
        verify(embeddingModel, never()).embed(anyList());
    }

    @Test
    void linksTheCostSheetToTheBiddingOfTheNotice() throws IOException {
        UploadedFileResponse notice = uploadNotice("5");
        when(identificationModel.isSameAgency(any(), any())).thenReturn(true);

        UploadedFileResponse costSheet = uploadCostSheet("planilha-linhares-ficticia.xlsx");

        assertThat(costSheet.bidding()).isEqualTo(notice.bidding());
    }

    @Test
    void keepsTheEstimatedValueOfTheCostSheetOutOfTheBidding() throws IOException {
        uploadCostSheet("modelo-planilha-custos.xlsx");

        assertThat(jdbcTemplate.queryForList("SELECT estimated_value FROM cost_sheets", BigDecimal.class)).containsExactly(new BigDecimal("240000.00"));
        assertThat(jdbcTemplate.queryForList("SELECT estimated_value FROM biddings", BigDecimal.class)).containsOnlyNulls();
    }

    @Test
    void reusesTheSameCostSheet() throws IOException {
        UploadedFileResponse first = uploadCostSheet("planilha-linhares-ficticia.xlsx");
        UploadedFileResponse second = uploadCostSheet("planilha-linhares-ficticia.xlsx");

        assertThat(second).isEqualTo(first);
        assertThat(costSheetRepository.count()).isEqualTo(1);
    }

    @Test
    void keepsTheCostSheetOutOfTheDocumentsOfTheBidding() throws IOException {
        UUID notice = uploadNotice("5").id();
        when(identificationModel.isSameAgency(any(), any())).thenReturn(true);
        UUID costSheet = uploadCostSheet("planilha-linhares-ficticia.xlsx").id();

        assertThat(uploadedFileService.biddingsInChat(chatWith(notice, costSheet)))
                .flatExtracting(BiddingFiles::fileIds)
                .containsExactly(notice);
        assertThat(uploadedFileService.biddingsInChat(chatWith(costSheet))).isEmpty();
    }

    @Test
    void doesNotTreatTheCostSheetAsNotice() throws IOException {
        UUID terms = uploadTerms("", "").id();
        UUID costSheet = uploadCostSheet("planilha-linhares-ficticia.xlsx").id();

        List<UploadedFileEntity> termsWithoutNotice = uploadedFileService.linkTermsInChat(chatWith(terms, costSheet));

        assertThat(termsWithoutNotice).extracting(UploadedFileEntity::getId).containsExactly(terms);
        verify(identificationModel, never()).findNoticeOfTerms(any(), any());
    }

    @Test
    void describesTheCostSheetInTheExcerpt() throws IOException {
        UUID costSheet = uploadCostSheet("planilha-linhares-ficticia.xlsx").id();

        assertThat(uploadedFileService.excerptOf(Set.of(costSheet))).isEqualTo("Arquivo: planilha-linhares-ficticia.xlsx\nPlanilha de custos: ");
    }

    @Test
    void usesTheLastCostSheetSentForEachBidding() throws IOException {
        UploadedFileResponse first = uploadCostSheet("planilha-linhares-ficticia.xlsx");
        UploadedFileResponse second = uploadCostSheet("modelo-planilha-custos.xlsx");
        UUID chatId = chatWith(first.id());
        sendLater(chatId, second.id(), 1);
        assertThat(costSheetsIn(chatId)).containsExactly(first.id(), second.id());

        jdbcTemplate.update("UPDATE uploaded_files SET bidding_id = ? WHERE id = ?", first.bidding().id(), second.id());
        entityManager.clear();
        assertThat(costSheetsIn(chatId)).containsExactly(second.id());

        sendLater(chatId, first.id(), 2);
        assertThat(costSheetsIn(chatId)).containsExactly(first.id());
    }

    @Test
    void simulatesTheBidWithTheCostsOfTheSheet() throws IOException {
        UploadedFileResponse costSheet = uploadCostSheet("planilha-linhares-ficticia.xlsx");
        jdbcTemplate.update("UPDATE biddings SET estimated_value = 72571 WHERE id = ?", costSheet.bidding().id());
        entityManager.clear();
        UUID chatId = chatWith(costSheet.id());

        assertThat(costSheetService.simulateBid(chatId, new BigDecimal("80000")))
                .contains("- Lance simulado para todo o contrato: R$ 80.000,00, R$ 7.429,00 acima do valor estimado")
                .contains("- Resultado: lucro de R$ 3.561,10 (4,45% do preço)")
                .contains("- Lucro mínimo: 7,00% em alocação de mão de obra, 15,00% em projeto de software");
        assertThat(costSheetService.simulateBid(chatId, new BigDecimal("70000")))
                .contains("- Resultado: prejuízo de R$ 5.573,90 (7,96% do preço)");
        assertThat(costSheetService.bidWithProfit(chatId, new BigDecimal("0.10")))
                .contains("- Lance para todo o contrato com lucro de 10,00% do preço: R$ 85.456,55, R$ 12.885,55 acima do valor estimado");
    }

    private List<UUID> costSheetsIn(UUID chatId) {
        return costSheetService.currentInChat(chatId)
                .stream()
                .map(costSheet -> costSheet.uploadedFile().getId())
                .toList();
    }

    private void sendLater(UUID chatId, UUID file, int minutes) {
        UUID messageId = UUID.randomUUID();
        jdbcTemplate.update("INSERT INTO messages (id, chat_id, sender, content, sent_at) VALUES (?, ?, 'USER', '', now() + make_interval(mins => ?))",
                messageId, chatId, minutes);
        jdbcTemplate.update("INSERT INTO message_files (message_id, uploaded_file_id) VALUES (?, ?)", messageId, file);
    }

    private UploadedFileResponse uploadCostSheet(String file) throws IOException {
        return uploadedFileService.upload(file, new ClassPathResource("evals/files/" + file).getContentAsByteArray());
    }

    private UUID uploadNotice(String number, String signature) throws IOException {
        identifyAs(new DocumentStart(1, 0), number, "");

        return uploadedFileService.upload("edital.pdf", TestPdf.withPages("Edital " + number, signature)).id();
    }

    private UUID chatWith(UUID... files) {
        UUID chatId = UUID.randomUUID();
        UUID messageId = UUID.randomUUID();
        jdbcTemplate.update("INSERT INTO chats (id, title) VALUES (?, 'Pregão')", chatId);
        jdbcTemplate.update("INSERT INTO messages (id, chat_id, sender, content, sent_at) VALUES (?, ?, 'USER', '', now())", messageId, chatId);
        Arrays.stream(files)
                .forEach(file -> jdbcTemplate.update("INSERT INTO message_files (message_id, uploaded_file_id) VALUES (?, ?)", messageId, file));

        return chatId;
    }

    private int chunkCount() {
        return jdbcTemplate.queryForObject("SELECT count(*) FROM uploaded_file_chunks", Integer.class);
    }

    private float[] embeddingOf(float... values) {
        return Arrays.copyOf(values, 1024);
    }

    private String vectorOf(float... values) {
        return Arrays.toString(embeddingOf(values));
    }

    private UploadedFileResponse uploadNotice(String number) throws IOException {
        identifyAs(new DocumentStart(1, 0), number, "");

        return uploadedFileService.upload("edital.pdf", TestPdf.withPages("Edital " + number));
    }

    private UploadedFileResponse uploadTerms(String number, String processNumber) throws IOException {
        identifyAs(new DocumentStart(0, 1), number, processNumber);

        return uploadedFileService.upload("termo.pdf", TestPdf.withPages("Termo " + number));
    }

    private void identifyAs(DocumentStart start, String number, String processNumber) {
        when(identificationModel.findDocumentStart(any())).thenReturn(start);
        when(identificationModel.extractBidding(any())).thenReturn(new ExtractedBidding(
                "Prefeitura de Linhares", "", "Pregão Eletrônico", number, number.isEmpty() ? "" : "2026", processNumber, "Suporte", ""));
    }

}

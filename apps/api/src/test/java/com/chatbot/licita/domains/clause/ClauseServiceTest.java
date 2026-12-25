package com.chatbot.licita.domains.clause;

import com.chatbot.licita.domains.clause.ReadClauses.ReadClause;
import com.chatbot.licita.domains.clause.ReadEvaluations.ReadEvaluation;
import com.chatbot.licita.domains.uploadedfile.BiddingFiles;
import com.chatbot.licita.domains.uploadedfile.UploadedFileEntity;
import com.chatbot.licita.domains.uploadedfile.UploadedFileType;
import com.chatbot.licita.evals.EvalDatabase;
import com.chatbot.licita.rag.DocumentCatalog;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DataJpaTest
@Testcontainers
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(ClauseService.class)
class ClauseServiceTest {

    @Container
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(EvalDatabase.PGVECTOR);

    @Autowired
    private ClauseService clauseService;

    @Autowired
    private ClauseRepository clauseRepository;

    @Autowired
    private EntityManager entityManager;

    @MockitoBean
    private ClauseReader clauseReader;

    @MockitoBean
    private ClauseEvaluator clauseEvaluator;

    @MockitoBean
    private DocumentCatalog documentCatalog;

    @BeforeEach
    void evaluateEveryClauseAsNormal() {
        when(documentCatalog.named(anyList())).thenReturn(List.of("13.303/2016"));
        when(clauseEvaluator.evaluate(anyList(), anyList())).thenAnswer(invocation -> new ReadEvaluations(
                IntStream.rangeClosed(1, invocation.<List<ClauseEntity>>getArgument(0).size())
                        .mapToObj(number -> new ReadEvaluation(number, "Dentro do comum.", null, RiskLevel.NORMAL))
                        .toList()));
    }

    @DynamicPropertySource
    static void connection(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Test
    void readsTheClausesOnceAndKeepsTheReadingOrder() {
        UploadedFileEntity notice = file("edital.pdf", UploadedFileType.NOTICE);
        UploadedFileEntity terms = file("tr.pdf", UploadedFileType.TERMS_OF_REFERENCE);
        when(clauseReader.read(anyList())).thenReturn(new ReadClauses("13.303/2016", List.of(
                new ReadClause("edital", ClauseTopic.PENALTIES, "Multa de mora de 0,5% ao dia sobre o valor contratado.", 30),
                new ReadClause("TR", ClauseTopic.SERVICE_LEVELS, "Glosa de 1% por chamado fora do prazo.", 45),
                new ReadClause("edital", ClauseTopic.ADJUSTMENT, "Preços irreajustáveis por 12 meses.", 28)
        )));

        clauseService.clausesOf(biddingOf(notice, terms));
        List<ClauseEntity> clauses = clauseService.clausesOf(biddingOf(notice, terms));

        assertThat(clauses)
                .extracting(clause -> clause.getUploadedFile().getName(), ClauseEntity::getTopic, ClauseEntity::getPage)
                .containsExactly(
                        tuple("edital.pdf", ClauseTopic.PENALTIES, 30),
                        tuple("tr.pdf", ClauseTopic.SERVICE_LEVELS, 45),
                        tuple("edital.pdf", ClauseTopic.ADJUSTMENT, 28)
                );
        verify(clauseReader, times(1)).read(anyList());
    }

    @Test
    void readsAgainWhenTheBiddingGetsAnUnreadFile() {
        UploadedFileEntity notice = file("edital.pdf", UploadedFileType.NOTICE);
        when(clauseReader.read(anyList())).thenReturn(new ReadClauses("13.303/2016", List.of(
                new ReadClause("edital", ClauseTopic.PAYMENT, "Pagamento em 30 dias.", 29)
        )));
        clauseService.clausesOf(biddingOf(notice));
        UploadedFileEntity terms = file("tr.pdf", UploadedFileType.TERMS_OF_REFERENCE);
        when(clauseReader.read(anyList())).thenReturn(new ReadClauses("13.303/2016", List.of(
                new ReadClause("edital", ClauseTopic.PAYMENT, "Pagamento em 30 dias após o aceite.", 29),
                new ReadClause("TR", ClauseTopic.DEADLINES, "Início em 5 dias úteis.", 40)
        )));

        clauseService.clausesOf(biddingOf(notice, terms));

        entityManager.flush();
        assertThat(clauseRepository.findAll())
                .extracting(ClauseEntity::getDescription)
                .containsExactlyInAnyOrder("Pagamento em 30 dias após o aceite.", "Início em 5 dias úteis.");
    }

    @Test
    void keepsTheRiskOfEachClauseWithTheLawOfTheBidding() {
        UploadedFileEntity notice = file("edital.pdf", UploadedFileType.NOTICE);
        when(clauseReader.read(anyList())).thenReturn(new ReadClauses("13.303/2016", List.of(
                new ReadClause("edital", ClauseTopic.PENALTIES, "Multa de mora de 0,5% ao dia.", 31),
                new ReadClause("edital", ClauseTopic.PAYMENT, "Pagamento em 30 dias.", 28)
        )));
        when(clauseEvaluator.evaluate(anyList(), eq(List.of("13.303/2016")))).thenReturn(new ReadEvaluations(List.of(
                new ReadEvaluation(2, "Pagamento em 30 dias.", null, RiskLevel.NORMAL),
                new ReadEvaluation(1, "Mora de 0,5% ao dia passa de 0,33%.", null, RiskLevel.HEAVY)
        )));

        List<ClauseEntity> clauses = clauseService.clausesOf(biddingOf(notice));

        assertThat(clauses)
                .extracting(ClauseEntity::getTopic, ClauseEntity::getRiskLevel, ClauseEntity::getRiskReason)
                .containsExactly(
                        tuple(ClauseTopic.PENALTIES, RiskLevel.HEAVY, "Mora de 0,5% ao dia passa de 0,33%."),
                        tuple(ClauseTopic.PAYMENT, RiskLevel.NORMAL, "Pagamento em 30 dias.")
                );
        verify(documentCatalog).named(List.of("13.303/2016"));
    }

    @Test
    void keepsTheGoverningLawInEveryFileOfTheBidding() {
        UploadedFileEntity notice = file("edital.pdf", UploadedFileType.NOTICE);
        UploadedFileEntity terms = file("tr.pdf", UploadedFileType.TERMS_OF_REFERENCE);
        when(clauseReader.read(anyList())).thenReturn(new ReadClauses("13.303/2016", List.of(
                new ReadClause("edital", ClauseTopic.PAYMENT, "Pagamento em 30 dias.", 28)
        )));

        clauseService.clausesOf(biddingOf(notice, terms));

        entityManager.flush();
        entityManager.clear();
        assertThat(entityManager.find(UploadedFileEntity.class, notice.getId()).getGoverningLaw()).isEqualTo("13.303/2016");
        assertThat(entityManager.find(UploadedFileEntity.class, terms.getId()).getGoverningLaw()).isEqualTo("13.303/2016");
    }

    @Test
    void readsTheClausesToFindTheLawInTheKnowledgeBase() {
        UploadedFileEntity notice = file("edital.pdf", UploadedFileType.NOTICE);
        when(clauseReader.read(anyList())).thenReturn(new ReadClauses("13.303/2016", List.of(
                new ReadClause("edital", ClauseTopic.PAYMENT, "Pagamento em 30 dias.", 28)
        )));
        when(documentCatalog.named(List.of("13.303/2016"))).thenReturn(List.of("Lei nº 13.303/2016"));

        clauseService.governingLawsOf(biddingOf(notice));

        assertThat(clauseService.governingLawsOf(biddingOf(notice))).containsExactly("Lei nº 13.303/2016");
        verify(clauseReader, times(1)).read(anyList());
    }

    @Test
    void leavesTheGoverningLawEmptyWhenTheNoticeDoesNotSayIt() {
        UploadedFileEntity notice = file("edital.pdf", UploadedFileType.NOTICE);
        when(clauseReader.read(anyList())).thenReturn(new ReadClauses(null, List.of(
                new ReadClause("edital", ClauseTopic.PAYMENT, "Pagamento em 30 dias.", 28)
        )));

        clauseService.clausesOf(biddingOf(notice));

        assertThat(notice.getGoverningLaw()).isNull();
    }

    @Test
    void rejectsAReadingWithAClauseLeftUnevaluated() {
        UploadedFileEntity notice = file("edital.pdf", UploadedFileType.NOTICE);
        when(clauseReader.read(anyList())).thenReturn(new ReadClauses(null, List.of(
                new ReadClause("edital", ClauseTopic.PAYMENT, "Pagamento em 30 dias.", 28)
        )));
        when(clauseEvaluator.evaluate(anyList(), anyList())).thenReturn(new ReadEvaluations(List.of()));

        assertThatThrownBy(() -> clauseService.clausesOf(biddingOf(notice)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Clause 1");
    }

    @Test
    void rejectsClauseOfAFileThatWasNotRead() {
        UploadedFileEntity notice = file("edital.pdf", UploadedFileType.NOTICE);
        when(clauseReader.read(anyList())).thenReturn(new ReadClauses("13.303/2016", List.of(
                new ReadClause("TR", ClauseTopic.DEADLINES, "Início em 5 dias úteis.", 40)
        )));

        assertThatThrownBy(() -> clauseService.clausesOf(biddingOf(notice)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("TR");
    }

    private UploadedFileEntity file(String name, UploadedFileType type) {
        UploadedFileEntity file = new UploadedFileEntity();
        file.setName(name);
        file.setContentHash(UUID.randomUUID().toString());
        file.setType(type);
        entityManager.persist(file);

        return file;
    }

    private BiddingFiles biddingOf(UploadedFileEntity... files) {
        List<UUID> fileIds = List.of(files)
                .stream()
                .map(UploadedFileEntity::getId)
                .toList();

        return new BiddingFiles(null, "Pregão 05/2026", "Pregão 05/2026", fileIds);
    }

}

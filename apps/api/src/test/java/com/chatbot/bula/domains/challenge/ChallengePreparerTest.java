package com.chatbot.bula.domains.challenge;

import com.chatbot.bula.domains.clause.ClauseEntity;
import com.chatbot.bula.domains.clause.ClauseService;
import com.chatbot.bula.domains.clause.ClauseTopic;
import com.chatbot.bula.domains.clause.RiskLevel;
import com.chatbot.bula.domains.inconsistency.InconsistencyEntity;
import com.chatbot.bula.domains.inconsistency.InconsistencyService;
import com.chatbot.bula.domains.uploadedfile.BiddingFiles;
import com.chatbot.bula.domains.uploadedfile.UploadedFileEntity;
import com.chatbot.bula.domains.uploadedfile.UploadedFileType;
import com.chatbot.bula.domains.uploadedfile.chunk.FileChunkIndex;
import com.chatbot.bula.domains.uploadedfile.chunk.PageReference;
import com.chatbot.bula.rag.ProvisionIndex;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ChallengePreparerTest {

    private static final List<String> LAWS = List.of("Lei nº 14.133/2021");
    private static final BiddingFiles BIDDING = new BiddingFiles(null, "Pregão 05/2026", "Pregão 05/2026", List.of(UUID.randomUUID()));

    private final ChallengeInterpreter interpreter = mock(ChallengeInterpreter.class);
    private final ChallengeDeadlines deadlines = mock(ChallengeDeadlines.class);
    private final ClauseService clauseService = mock(ClauseService.class);
    private final InconsistencyService inconsistencyService = mock(InconsistencyService.class);
    private final FileChunkIndex fileChunkIndex = mock(FileChunkIndex.class);
    private final ProvisionIndex provisionIndex = mock(ProvisionIndex.class);
    private final ChallengePreparer preparer = new ChallengePreparer(interpreter, deadlines, clauseService,
            inconsistencyService, fileChunkIndex, provisionIndex);

    @BeforeEach
    void findDeadlineAndLaw() {
        when(deadlines.of(eq(BIDDING), any())).thenReturn(new ChallengeDeadline(null, null, "Prazo do edital."));
        when(clauseService.governingLawsOf(BIDDING)).thenReturn(LAWS);
    }

    @Test
    void challengesOnlyTheClausesWithIllegalSigns() {
        ask(ChallengeType.IMPUGNATION, "");
        when(clauseService.clausesOf(BIDDING)).thenReturn(List.of(
                clause("Multa de 50% do contrato.", 31, RiskLevel.ILLEGAL_SIGN),
                clause("Multa de mora de 0,5% ao dia.", 32, RiskLevel.HEAVY)
        ));
        Document article = new Document("Art. 156, § 3º: a multa não excede 30%.");
        when(provisionIndex.search("Multas e sanções: Multa de 50% do contrato.", LAWS, 3)).thenReturn(List.of(article));

        ChallengeMaterial material = preparer.prepare(BIDDING, "redija a impugnação", List.of());

        assertThat(material.points()).isEqualTo("- Multas e sanções (edital, p. 31): Multa de 50% do contrato."
                + " Motivo: Passa do limite. Fundamento: Lei 14.133/2021, art. 156, § 3º.");
        assertThat(material.chunks()).extracting(PageReference::of).extracting(PageReference::page).containsExactly(31);
        assertThat(material.provisions()).containsExactly(article);
    }

    @Test
    void keepsAProvisionOnceWhenTwoClausesFindIt() {
        ask(ChallengeType.IMPUGNATION, "");
        when(clauseService.clausesOf(BIDDING)).thenReturn(List.of(
                clause("Multa de 50% do contrato.", 31, RiskLevel.ILLEGAL_SIGN),
                clause("Multa de 40% da parcela.", 33, RiskLevel.ILLEGAL_SIGN)
        ));
        Document article = new Document("Art. 156, § 3º: a multa não excede 30%.");
        when(provisionIndex.search(anyString(), eq(LAWS), anyInt())).thenReturn(List.of(article));

        assertThat(preparer.prepare(BIDDING, "redija a impugnação", List.of()).provisions()).containsExactly(article);
    }

    @Test
    void asksToClarifyTheInconsistencies() {
        ask(ChallengeType.CLARIFICATION, "");
        InconsistencyEntity inconsistency = new InconsistencyEntity();
        inconsistency.setUploadedFile(notice());
        inconsistency.setPage(35);
        inconsistency.setExcerpt("Não haverá garantia.");
        inconsistency.setDescription("Garantia contratual");
        inconsistency.setProposalEffect("Muda o custo.");
        when(inconsistencyService.inconsistenciesOf(BIDDING)).thenReturn(List.of(inconsistency));

        ChallengeMaterial material = preparer.prepare(BIDDING, "peça esclarecimento das divergências", List.of());

        assertThat(material.type()).isEqualTo(ChallengeType.CLARIFICATION);
        assertThat(material.points()).isEqualTo("## Garantia contratual\n- Trecho (edital, p. 35): Não haverá garantia.\n"
                + "- Efeito na proposta: Muda o custo.");
        assertThat(material.provisions()).isEmpty();
        verifyNoInteractions(clauseService, provisionIndex);
    }

    @Test
    void challengesTheCitedPointWithTheNoticeAndTheLaw() {
        ask(ChallengeType.IMPUGNATION, "capital social de 20%");
        Document excerpt = new Document("Capital social mínimo de 20%.", new PageReference("edital.pdf", "edital", 12).toMetadata());
        Document article = new Document("Art. 69, § 4º: até 10% do valor estimado.");
        when(fileChunkIndex.search("capital social de 20%", BIDDING.fileIds(), 6)).thenReturn(List.of(excerpt));
        when(provisionIndex.search("capital social de 20%", LAWS, 3)).thenReturn(List.of(article));

        ChallengeMaterial material = preparer.prepare(BIDDING, "contesta o capital social de 20%", List.of());

        assertThat(material.points()).isEqualTo("capital social de 20%\n\nTrechos do edital:\n[edital, p. 12]\nCapital social mínimo de 20%.");
        assertThat(material.chunks()).containsExactly(excerpt);
        assertThat(material.provisions()).containsExactly(article);
    }

    @Test
    void leavesThePointsEmptyWhenNoClauseLooksIllegal() {
        ask(ChallengeType.IMPUGNATION, "");
        when(clauseService.clausesOf(BIDDING)).thenReturn(List.of(clause("Pagamento em 30 dias.", 28, RiskLevel.NORMAL)));

        ChallengeMaterial material = preparer.prepare(BIDDING, "redija a impugnação", List.of());

        assertThat(material.points()).isEmpty();
        assertThat(material.provisions()).isEmpty();
    }

    @Test
    void letsThePageOfTheDeadlineBeCited() {
        ask(ChallengeType.IMPUGNATION, "");
        when(clauseService.clausesOf(BIDDING)).thenReturn(List.of(clause("Multa de 50% do contrato.", 31, RiskLevel.ILLEGAL_SIGN)));
        when(deadlines.of(BIDDING, ChallengeType.IMPUGNATION))
                .thenReturn(new ChallengeDeadline(null, new PageReference("edital.pdf", "edital", 14), "Prazo (edital, p. 14)."));

        assertThat(preparer.prepare(BIDDING, "redija a impugnação", List.of()).citablePages())
                .extracting(PageReference::of)
                .extracting(PageReference::page)
                .containsExactly(31, 14);
    }

    private void ask(ChallengeType type, String point) {
        when(interpreter.understand(anyString(), anyList())).thenReturn(new UnderstoodChallenge(type, point));
    }

    private ClauseEntity clause(String description, int page, RiskLevel riskLevel) {
        ClauseEntity clause = new ClauseEntity();
        clause.setUploadedFile(notice());
        clause.setTopic(ClauseTopic.PENALTIES);
        clause.setDescription(description);
        clause.setPage(page);
        clause.setRiskLevel(riskLevel);
        clause.setRiskReason("Passa do limite.");
        clause.setLegalBasis("Lei 14.133/2021, art. 156, § 3º");

        return clause;
    }

    private UploadedFileEntity notice() {
        UploadedFileEntity file = new UploadedFileEntity();
        file.setName("edital.pdf");
        file.setType(UploadedFileType.NOTICE);

        return file;
    }

}

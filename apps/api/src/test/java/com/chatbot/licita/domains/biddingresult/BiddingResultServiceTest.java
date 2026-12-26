package com.chatbot.licita.domains.biddingresult;

import com.chatbot.licita.domains.bidding.BiddingEntity;
import com.chatbot.licita.domains.bidding.BiddingIndex;
import com.chatbot.licita.domains.bidding.BiddingService;
import com.chatbot.licita.domains.biddingresult.pncp.PncpAgency;
import com.chatbot.licita.domains.biddingresult.pncp.PncpApi;
import com.chatbot.licita.domains.biddingresult.pncp.PncpItem;
import com.chatbot.licita.domains.biddingresult.pncp.PncpItemResult;
import com.chatbot.licita.domains.biddingresult.pncp.PncpPurchase;
import com.chatbot.licita.domains.biddingresult.pncp.PncpPurchaseSearch;
import com.chatbot.licita.domains.biddingresult.pncp.PncpUnit;
import com.chatbot.licita.domains.biddingresult.pncp.PncpWinners;
import com.chatbot.licita.domains.uploadedfile.identification.IdentificationModel;
import com.chatbot.licita.evals.EvalDatabase;
import com.chatbot.licita.exceptions.InPersonBiddingsUnavailableException;
import com.chatbot.licita.mappers.BiddingMapperImpl;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@DataJpaTest
@Testcontainers
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({BiddingResultService.class, PncpWinners.class, BiddingService.class, BiddingIndex.class, BiddingMapperImpl.class})
class BiddingResultServiceTest {

    private static final String CNPJ = "27834977000160";
    private static final String PNCP_NUMBER = "27834977000160-1-000024/2026";

    @Container
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(EvalDatabase.PGVECTOR);

    @Autowired
    private BiddingResultService biddingResultService;

    @Autowired
    private BiddingResultRepository biddingResultRepository;

    @Autowired
    private EntityManager entityManager;

    @MockitoBean
    private PncpPurchaseSearch pncpPurchaseSearch;

    @MockitoBean
    private PncpApi pncpApi;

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
    void embedsAnyObject() {
        when(embeddingModel.embed(anyString())).thenReturn(new float[1024]);
    }

    @Test
    void savesTheWinnersAndReadsThePortalOnlyOnce() {
        BiddingEntity bidding = bidding();
        when(pncpPurchaseSearch.find(bidding)).thenReturn(List.of(purchase(24), purchase(62)));
        when(pncpApi.itemsOf(CNPJ, 2026, 62, 1, 500)).thenReturn(List.of(
                new PncpItem(1, "Instalação", true),
                new PncpItem(2, "Licenças", true),
                new PncpItem(3, "Treinamento", false)
        ));
        when(pncpApi.resultsOf(CNPJ, 2026, 62, 1)).thenReturn(List.of(result("MONITCALL", "3000.50", null, 1)));
        when(pncpApi.resultsOf(CNPJ, 2026, 62, 2)).thenReturn(List.of(
                result("DESCLASSIFICADA", "40000", "2026-08-01T10:00:00", 1),
                result("MONITCALL", "46680", null, 1),
                result("CADASTRO DE RESERVA", "46680", null, 2)
        ));

        biddingResultService.outcomeOf(bidding);
        entityManager.flush();
        entityManager.clear();

        assertThat(biddingResultService.outcomeOf(bidding).results())
                .extracting(BiddingResultEntity::getItemNumber, BiddingResultEntity::getItemDescription, BiddingResultEntity::getWinnerName, result -> result.getTotalPrice().toBigInteger().intValue())
                .containsExactly(tuple(1, "Instalação", "MONITCALL", 3000), tuple(2, "Licenças", "MONITCALL", 46680));
        assertThat(entityManager.find(BiddingEntity.class, bidding.getId()).getPncpNumber()).isEqualTo("27834977000160-1-000062/2026");
        verify(pncpPurchaseSearch, times(1)).find(any(BiddingEntity.class));
    }

    @Test
    void savesNothingAndAsksAgainWhileThereIsNoWinner() {
        BiddingEntity bidding = bidding();
        when(pncpPurchaseSearch.find(bidding)).thenReturn(List.of(purchase(24)));
        when(pncpApi.itemsOf(CNPJ, 2026, 24, 1, 500)).thenReturn(List.of(new PncpItem(1, "Instalação", false)));

        assertThat(biddingResultService.outcomeOf(bidding)).isEqualTo(BiddingOutcome.withoutWinner(List.of(purchase(24))));
        assertThat(biddingResultService.outcomeOf(bidding).status()).isEqualTo(OutcomeStatus.WITHOUT_WINNER);

        assertThat(biddingResultRepository.count()).isZero();
        assertThat(bidding.getPncpNumber()).isNull();
        verify(pncpPurchaseSearch, times(2)).find(bidding);
    }

    @Test
    void tellsWhenTheBiddingIsNotOnThePortal() {
        BiddingEntity bidding = bidding();
        when(pncpPurchaseSearch.find(bidding)).thenReturn(List.of());

        assertThat(biddingResultService.outcomeOf(bidding).status()).isEqualTo(OutcomeStatus.NOT_FOUND);
    }

    @Test
    void tellsWhenThePortalDoesNotAnswer() {
        BiddingEntity bidding = bidding();
        when(pncpPurchaseSearch.find(bidding)).thenThrow(new ResourceAccessException("timeout"));

        assertThat(biddingResultService.outcomeOf(bidding).status()).isEqualTo(OutcomeStatus.UNAVAILABLE);
    }

    @Test
    void tellsWhenOnlyTheInPersonBiddingsCouldNotBeListed() {
        BiddingEntity bidding = bidding();
        when(pncpPurchaseSearch.find(bidding)).thenThrow(new InPersonBiddingsUnavailableException(new ResourceAccessException("timeout")));

        assertThat(biddingResultService.outcomeOf(bidding).status()).isEqualTo(OutcomeStatus.IN_PERSON_UNAVAILABLE);
    }

    @Test
    void savesTheWinnersOfABiddingWithoutFiles() {
        when(pncpApi.purchaseOf(CNPJ, 2026, 24)).thenReturn(purchase(24));
        publishWinnerOf(24);

        BiddingOutcome outcome = biddingResultService.outcomeOf(PNCP_NUMBER);

        assertThat(outcome.results()).extracting(BiddingResultEntity::getWinnerName).containsExactly("MONITCALL");
        assertThat(outcome.bidding().label()).isEqualTo("Pregão Eletrônico 5/2026 - SAAE");
        assertThat(outcome.bidding().getPncpNumber()).isEqualTo("27834977000160-1-000024/2026");
    }

    @Test
    void readsTheChosenBiddingOnlyOnce() {
        when(pncpApi.purchaseOf(CNPJ, 2026, 24)).thenReturn(purchase(24));
        publishWinnerOf(24);

        biddingResultService.outcomeOf(PNCP_NUMBER);
        entityManager.flush();
        entityManager.clear();

        assertThat(biddingResultService.outcomeOf(PNCP_NUMBER).results()).hasSize(1);
        verify(pncpApi, times(1)).purchaseOf(CNPJ, 2026, 24);
        verifyNoInteractions(pncpPurchaseSearch);
    }

    @Test
    void tellsWhenThePncpNumberDoesNotExist() {
        when(pncpApi.purchaseOf(CNPJ, 2026, 99)).thenThrow(HttpClientErrorException.create(HttpStatus.NOT_FOUND, "", HttpHeaders.EMPTY, new byte[0], null));

        assertThat(biddingResultService.outcomeOf("27834977000160-1-000099/2026").status()).isEqualTo(OutcomeStatus.NOT_FOUND);
        assertThat(biddingResultService.outcomeOf("5/2026").status()).isEqualTo(OutcomeStatus.NOT_FOUND);
    }

    private void publishWinnerOf(int sequence) {
        when(pncpApi.itemsOf(CNPJ, 2026, sequence, 1, 500)).thenReturn(List.of(new PncpItem(1, "Licenças", true)));
        when(pncpApi.resultsOf(CNPJ, 2026, sequence, 1)).thenReturn(List.of(result("MONITCALL", "46680", null, 1)));
    }

    private BiddingEntity bidding() {
        BiddingEntity bidding = new BiddingEntity();
        bidding.setAgencyName("SAAE de Linhares");
        bidding.setNumber("5");
        bidding.setYear(2026);
        entityManager.persist(bidding);

        return bidding;
    }

    private PncpPurchase purchase(int sequence) {
        return new PncpPurchase("27834977000160-1-0000" + sequence + "/2026", sequence, "000005", 2026, "001361/2025", "Pregão - Eletrônico", "Mensageria",
                new PncpAgency(CNPJ, "SAAE"), new PncpUnit("SEDE", "ES"), null);
    }

    private PncpItemResult result(String supplier, String total, String canceledAt, int rank) {
        return new PncpItemResult("03063803000183", supplier, BigDecimal.ONE, new BigDecimal(total), new BigDecimal(total),
                LocalDate.of(2026, 8, 10), canceledAt, rank);
    }

}

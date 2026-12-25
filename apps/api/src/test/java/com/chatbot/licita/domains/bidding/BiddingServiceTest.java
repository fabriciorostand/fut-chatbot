package com.chatbot.licita.domains.bidding;

import com.chatbot.licita.domains.uploadedfile.identification.IdentificationModel;
import com.chatbot.licita.evals.EvalDatabase;
import com.chatbot.licita.mappers.BiddingMapperImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.embedding.EmbeddingModel;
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

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@DataJpaTest
@Testcontainers
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({BiddingService.class, BiddingIndex.class, BiddingMapperImpl.class})
class BiddingServiceTest {

    private static final String CITY_HALL = "Prefeitura de Linhares";
    private static final String CITY_HALL_CNPJ = "11111111000111";

    @Container
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(EvalDatabase.PGVECTOR);

    @Autowired
    private BiddingService biddingService;

    @Autowired
    private BiddingRepository biddingRepository;

    @Autowired
    private BiddingIndex biddingIndex;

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
    void findsTheClosestObjectsAndFollowsTheirChanges() {
        when(embeddingModel.embed("Vigilância")).thenReturn(embeddingOf(1, 0));
        when(embeddingModel.embed("Portaria")).thenReturn(embeddingOf(1, 1));
        when(embeddingModel.embed("Merenda")).thenReturn(embeddingOf(0, 1));
        BiddingEntity changed = registerObject("5", "Vigilância");
        BiddingEntity concierge = registerObject("6", "Portaria");
        BiddingEntity meals = registerObject("7", "Merenda");
        register(CITY_HALL, CITY_HALL_CNPJ, "Pregão", "8", null);

        assertThat(biddingIndex.closestTo("Vigilância", List.of(), 2)).containsExactly(changed, concierge);

        registerObject("5", "Merenda");

        assertThat(biddingIndex.closestTo("Vigilância", List.of(meals.getId()), 5)).containsExactly(concierge, changed);
    }

    @Test
    void separatesAgenciesWithTheSameNumber() {
        register(CITY_HALL, CITY_HALL_CNPJ, "Pregão", "5", null);
        register("Câmara de Linhares", "22222222000122", "Pregão", "5", null);

        assertThat(biddingRepository.count()).isEqualTo(2);
        verifyNoInteractions(identificationModel);
    }

    @Test
    void asksModelWhenAgencyNamesDifferAndCnpjIsMissing() {
        when(identificationModel.isSameAgency(CITY_HALL, "Município de Linhares")).thenReturn(true);
        register(CITY_HALL, CITY_HALL_CNPJ, "Pregão", "5", null);

        register("Município de Linhares", null, "Pregão", "5", null);
        register("Câmara de Linhares", null, "Pregão", "5", null);

        assertThat(biddingRepository.findAll()).extracting(BiddingEntity::getAgencyCnpj)
                .containsExactlyInAnyOrder(CITY_HALL_CNPJ, null);
    }

    @Test
    void findsBiddingByProcessNumber() {
        BiddingEntity notice = register(CITY_HALL, null, "Pregão", "5", "1361/2025");
        BiddingEntity terms = register(CITY_HALL, null, null, null, "1361/2025");

        assertThat(terms).isEqualTo(notice);
    }

    @Test
    void separatesPublishedBiddingsOfTheSameAgencyByTheProcess() {
        BiddingEntity south = biddingService.registerPublished(published("35014.000001/2025-11"));
        BiddingEntity north = biddingService.registerPublished(published("35014.000002/2025-22"));
        south.setPncpNumber("29979036000140-1-000044/2025");
        north.setPncpNumber("29979036000140-1-000031/2025");

        BiddingEntity notice = register(CITY_HALL, CITY_HALL_CNPJ, "Pregão Eletrônico", "5", "35014.000002/2025");

        assertThat(notice).isEqualTo(north);
        assertThat(biddingRepository.count()).isEqualTo(2);
    }

    @Test
    void separatesModalitiesWithTheSameNumber() {
        register(CITY_HALL, null, "Pregão Eletrônico", "5", null);
        register(CITY_HALL, null, "Concorrência", "5", null);

        assertThat(biddingRepository.count()).isEqualTo(2);
    }

    @Test
    void termsOnlyFillWhatIsMissing() {
        biddingService.register(details("Suporte técnico", null), true);

        BiddingEntity bidding = biddingService.register(details("Outro objeto", "100.00"), false).orElseThrow();

        assertThat(bidding.getObject()).isEqualTo("Suporte técnico");
        assertThat(bidding.getEstimatedValue()).isEqualByComparingTo("100.00");
    }

    @Test
    void newNoticeReplacesDataWithoutErasingWhatItOmits() {
        biddingService.register(details("Suporte técnico", "100.00"), true);

        BiddingEntity bidding = biddingService.register(details("Suporte técnico e nuvem", null), true).orElseThrow();

        assertThat(bidding.getObject()).isEqualTo("Suporte técnico e nuvem");
        assertThat(bidding.getEstimatedValue()).isEqualByComparingTo("100.00");
        assertThat(biddingRepository.count()).isEqualTo(1);
    }

    private BiddingDetails published(String processNumber) {
        return new BiddingDetails(CITY_HALL, CITY_HALL_CNPJ, "Pregão Eletrônico", "5", 2026, processNumber, null, null, null);
    }

    private BiddingEntity register(String agencyName, String cnpj, String modality, String number, String processNumber) {
        Integer year = number == null ? null : 2026;

        return biddingService.register(new BiddingDetails(agencyName, cnpj, modality, number, year, processNumber, null, null, null), true)
                .orElseThrow();
    }

    private BiddingEntity registerObject(String number, String object) {
        return biddingService.register(new BiddingDetails(CITY_HALL, CITY_HALL_CNPJ, "Pregão", number, 2026, null, object, null, null), true)
                .orElseThrow();
    }

    private float[] embeddingOf(float... values) {
        return Arrays.copyOf(values, 1024);
    }

    private BiddingDetails details(String object, String estimatedValue) {
        BigDecimal value = estimatedValue == null ? null : new BigDecimal(estimatedValue);

        return new BiddingDetails(CITY_HALL, null, "Pregão", "5", 2026, null, object, value, null);
    }

}

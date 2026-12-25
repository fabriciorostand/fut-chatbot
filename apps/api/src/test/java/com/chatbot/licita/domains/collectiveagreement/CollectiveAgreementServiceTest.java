package com.chatbot.licita.domains.collectiveagreement;

import com.chatbot.licita.evals.EvalDatabase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

@DataJpaTest
@Testcontainers
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class CollectiveAgreementServiceTest {

    @Container
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(EvalDatabase.PGVECTOR);

    private static final ZoneId SAO_PAULO = ZoneId.of("America/Sao_Paulo");

    @Autowired
    private CollectiveAgreementRepository collectiveAgreementRepository;

    @DynamicPropertySource
    static void connection(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Test
    void describesTheAgreementLoadedByTheMigration() {
        assertThat(serviceOn(LocalDate.of(2026, 12, 22)).describe())
                .startsWith("Convenção coletiva: Sindpd-SP/Seprosp 2026/2027, registro SP002635/2026\nEstado em que vale: SP")
                .contains("Vigência: 01/01/2026 a 31/12/2027")
                .contains("- Digitador: R$ 2.250,00 para 30 horas por semana, em vigor desde 01/01/2026")
                .contains("- Atividade técnica de suporte de help desk: R$ 2.500,00 para 40 horas por semana")
                .contains("- Vale-refeição ou alimentação: R$ 32,00 por dia, 22 dias por mês (R$ 704,00 por mês)")
                .doesNotContain("R$ 34,00", "ainda não foi cadastrado");
    }

    @Test
    void warnsAboutTheMissingAdjustmentWhenTheYearTurns() {
        assertThat(serviceOn(LocalDate.of(2027, 1, 1)).describe())
                .contains("- Digitador: R$ 2.250,00 para 30 horas por semana, em vigor desde 01/01/2026 (o reajuste de 2027 ainda não foi cadastrado)")
                .contains("- Vale-refeição ou alimentação: R$ 34,00 por dia, 22 dias por mês (R$ 748,00 por mês), para jornada de 8 horas por dia, em vigor desde 01/01/2027")
                .doesNotContain("R$ 32,00");
    }

    @Test
    void calculatesTheFloorForTheHoursOfTheRole() {
        assertThat(serviceOn(LocalDate.of(2026, 12, 22)).floorsInForce())
                .extracting(FloorEntity::getRole, floor -> floor.salaryFor(20).toPlainString())
                .containsExactlyInAnyOrder(
                        tuple("Digitador", "1500.00"),
                        tuple("Menor função ou atividade administrativa", "900.00"),
                        tuple("Menor função ou atividade técnica de informática", "1250.00"),
                        tuple("Atividade técnica de suporte de help desk", "1250.00")
                );
    }

    private CollectiveAgreementService serviceOn(LocalDate date) {
        Clock clock = Clock.fixed(date.atStartOfDay(SAO_PAULO).toInstant(), SAO_PAULO);

        return new CollectiveAgreementService(collectiveAgreementRepository, clock);
    }

}

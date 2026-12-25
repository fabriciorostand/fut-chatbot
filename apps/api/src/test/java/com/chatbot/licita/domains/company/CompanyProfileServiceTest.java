package com.chatbot.licita.domains.company;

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
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Testcontainers
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class CompanyProfileServiceTest {

    @Container
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(EvalDatabase.PGVECTOR);

    private static final ZoneId SAO_PAULO = ZoneId.of("America/Sao_Paulo");

    @Autowired
    private CompanyProfileRepository companyProfileRepository;

    @Autowired
    private CnaeRepository cnaeRepository;

    @Autowired
    private CertificateRepository certificateRepository;

    @Autowired
    private AttestationRepository attestationRepository;

    @DynamicPropertySource
    static void connection(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Test
    void describesTheCompanyLoadedByTheMigration() {
        String profile = profileOn(LocalDate.of(2026, 12, 21));

        assertThat(profile)
                .startsWith("Data de hoje: 21/12/2026")
                .contains("Empresa: Teste Tecnologia Ltda., CNPJ 99.999.999/9999-99, São Paulo/SP")
                .contains("Receita anual: R$ 28.000.000,00")
                .contains("Microempresa ou empresa de pequeno porte: não")
                .contains("- Liquidez geral: 1,45")
                .contains("- Patrimônio líquido: R$ 4.200.000,00")
                .contains("- 6209-1/00 (principal): Suporte técnico")
                .contains("- Seguradora Teste S.A. (cliente privado): Desenvolvimento e manutenção de software, 6.000 pontos de função, por 18 meses");
    }

    @Test
    void describesOnlyTheAskedSubjects() {
        String profile = serviceOn(LocalDate.of(2026, 12, 21))
                .describe(List.of(CompanySubject.CERTIFICATES, CompanySubject.ACTIVITIES, CompanySubject.CERTIFICATES));

        assertThat(profile)
                .startsWith("Data de hoje: 21/12/2026")
                .containsOnlyOnce("Certidões:")
                .containsOnlyOnce("CNAEs:")
                .doesNotContain("Teste Tecnologia", "Receita anual", "Patrimônio líquido", "Atestados", "cliente privado");
    }

    @Test
    void keepsTheRevenueOnlyInTheFinances() {
        CompanyProfileService service = serviceOn(LocalDate.of(2026, 12, 21));

        assertThat(service.describe(List.of(CompanySubject.IDENTIFICATION))).doesNotContain("Receita anual", "Patrimônio líquido");
        assertThat(service.describe(List.of(CompanySubject.FINANCES))).contains("Receita anual: R$ 28.000.000,00", "Patrimônio líquido");
    }

    @Test
    void readsTheMinimumProfitsLoadedByTheMigration() {
        MinimumProfits minimumProfits = serviceOn(LocalDate.of(2026, 12, 21)).minimumProfits();

        assertThat(minimumProfits.staffing()).isEqualByComparingTo("0.07");
        assertThat(minimumProfits.software()).isEqualByComparingTo("0.15");
    }

    @Test
    void calculatesTheSituationOfEachCertificate() {
        String profile = profileOn(LocalDate.of(2026, 12, 21));

        assertThat(profile)
                .contains("- Certidão de tributos mobiliários (Prefeitura de São Paulo): validade 30/11/2026, vencida há 21 dias")
                .contains("- Certificado de regularidade do FGTS (Caixa Econômica Federal): validade 08/01/2027, vigente, vence em 18 dias");
    }

    @Test
    void countsTheLastDaysOfACertificate() {
        assertThat(profileOn(LocalDate.of(2027, 1, 7))).contains("validade 08/01/2027, vigente, vence em 1 dia");
        assertThat(profileOn(LocalDate.of(2027, 1, 8))).contains("validade 08/01/2027, vigente, vence hoje");
        assertThat(profileOn(LocalDate.of(2027, 1, 9))).contains("validade 08/01/2027, vencida há 1 dia");
    }

    @Test
    void describesTheCertificatesOnTheConferenceDate() {
        String profile = serviceOn(LocalDate.of(2026, 12, 21)).describeOn(LocalDate.of(2027, 1, 9));

        assertThat(profile)
                .startsWith("Data da conferência: 09/01/2027")
                .contains("validade 08/01/2027, vencida há 1 dia");
    }

    @Test
    void hidesTheClientsOfTheAttestationsInTheConference() {
        String profile = serviceOn(LocalDate.of(2026, 12, 21)).describeOn(LocalDate.of(2027, 1, 9));

        assertThat(profile)
                .contains("Empresa: Teste Tecnologia Ltda.", "Receita anual: R$ 28.000.000,00", "Patrimônio líquido", "CNAEs:", "Certidões:")
                .contains("- Cliente privado: Desenvolvimento e manutenção de software, 6.000 pontos de função, por 18 meses")
                .doesNotContain("Seguradora", "Varejo", "Hospitalar", "Transportadora");
    }

    @Test
    void identifiesTheCompanyWithoutItsFinancialData() {
        assertThat(serviceOn(LocalDate.of(2026, 12, 21)).identification())
                .isEqualTo("Teste Tecnologia Ltda., CNPJ 99.999.999/9999-99, São Paulo/SP");
    }

    private String profileOn(LocalDate today) {
        return serviceOn(today).describe(List.of(CompanySubject.values()));
    }

    private CompanyProfileService serviceOn(LocalDate today) {
        Clock clock = Clock.fixed(today.atStartOfDay(SAO_PAULO).toInstant(), SAO_PAULO);

        return new CompanyProfileService(companyProfileRepository, cnaeRepository, certificateRepository,
                attestationRepository, clock);
    }

}

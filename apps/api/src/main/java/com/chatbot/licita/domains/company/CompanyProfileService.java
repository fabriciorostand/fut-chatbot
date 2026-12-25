package com.chatbot.licita.domains.company;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class CompanyProfileService {

    private static final Locale BRAZIL = Locale.forLanguageTag("pt-BR");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final CompanyProfileRepository companyProfileRepository;
    private final CnaeRepository cnaeRepository;
    private final CertificateRepository certificateRepository;
    private final AttestationRepository attestationRepository;
    private final Clock clock;

    @Transactional(readOnly = true)
    public String describe(List<CompanySubject> subjects) {
        LocalDate today = LocalDate.now(clock);
        CompanyProfileEntity profile = currentProfile();
        Stream<String> descriptions = subjects.stream()
                .distinct()
                .map(subject -> describe(subject, profile, today));

        return Stream.concat(Stream.of("Data de hoje: " + today.format(DATE)), descriptions)
                .collect(Collectors.joining("\n\n"));
    }

    @Transactional(readOnly = true)
    public String describeOn(LocalDate date) {
        CompanyProfileEntity profile = currentProfile();

        return String.join("\n\n",
                "Data da conferência: " + date.format(DATE),
                identificationOf(profile),
                financesOf(profile),
                activities(),
                certificates(date),
                attestationsWithoutClients());
    }

    @Transactional(readOnly = true)
    public String identification() {
        return registrationOf(currentProfile());
    }

    @Transactional(readOnly = true)
    public MinimumProfits minimumProfits() {
        CompanyProfileEntity profile = currentProfile();

        return new MinimumProfits(profile.getStaffingMinimumProfit(), profile.getSoftwareMinimumProfit());
    }

    private CompanyProfileEntity currentProfile() {
        return companyProfileRepository.findFirstBy()
                .orElseThrow();
    }

    private String describe(CompanySubject subject, CompanyProfileEntity profile, LocalDate date) {
        return switch (subject) {
            case IDENTIFICATION -> identificationOf(profile);
            case FINANCES -> financesOf(profile);
            case ACTIVITIES -> activities();
            case CERTIFICATES -> certificates(date);
            case ATTESTATIONS -> attestations();
        };
    }

    private String identificationOf(CompanyProfileEntity profile) {
        return """
                Empresa: %s
                Funcionários: %d
                Regime tributário: %s
                Microempresa ou empresa de pequeno porte: %s"""
                .formatted(registrationOf(profile),
                        profile.getEmployees(), profile.getTaxRegime(),
                        profile.getSmallBusiness() ? "sim" : "não");
    }

    private String registrationOf(CompanyProfileEntity profile) {
        return "%s, CNPJ %s, %s/%s"
                .formatted(profile.getLegalName(), cnpjOf(profile.getCnpj()), profile.getCity(), profile.getState());
    }

    private String financesOf(CompanyProfileEntity profile) {
        return """
                Receita anual: %s
                Balanço do exercício de %d:
                - Liquidez geral: %s
                - Solvência geral: %s
                - Liquidez corrente: %s
                - Patrimônio líquido: %s"""
                .formatted(money(profile.getAnnualRevenue()), profile.getBalanceYear(), index(profile.getGeneralLiquidity()), index(profile.getSolvency()),
                        index(profile.getCurrentLiquidity()), money(profile.getEquity()));
    }

    private String activities() {
        return "CNAEs:\n" + cnaeRepository.findAllByOrderByMainDescCodeAsc()
                .stream()
                .map(cnae -> "- " + cnae.getCode() + (cnae.getMain() ? " (principal)" : " (secundário)") + ": " + cnae.getDescription())
                .collect(Collectors.joining("\n"));
    }

    private String certificates(LocalDate date) {
        return "Certidões:\n" + certificateRepository.findAllByOrderByExpiresOnAsc()
                .stream()
                .map(certificate -> "- " + certificate.getName() + " (" + certificate.getIssuer() + "): validade "
                        + certificate.getExpiresOn().format(DATE) + ", " + situationOf(certificate.getExpiresOn(), date))
                .collect(Collectors.joining("\n"));
    }

    private String situationOf(LocalDate expiresOn, LocalDate date) {
        long days = ChronoUnit.DAYS.between(date, expiresOn);

        if (days < 0) {
            return "vencida há " + daysText(-days);
        }

        if (days == 0) {
            return "vigente, vence hoje";
        }

        return "vigente, vence em " + daysText(days);
    }

    private String attestations() {
        return attestationsBy(attestation -> attestation.getClientName() + " (cliente privado)");
    }

    private String attestationsWithoutClients() {
        return attestationsBy(attestation -> "Cliente privado");
    }

    private String attestationsBy(Function<AttestationEntity, String> client) {
        return "Atestados de capacidade técnica:\n" + attestationRepository.findAllByOrderByClientNameAsc()
                .stream()
                .map(attestation -> "- " + client.apply(attestation) + ": " + attestation.getService()
                        + ", " + amount(attestation.getQuantity()) + " " + attestation.getUnit()
                        + ", por " + attestation.getMonths() + " meses")
                .collect(Collectors.joining("\n"));
    }

    private String daysText(long days) {
        return days == 1 ? "1 dia" : days + " dias";
    }

    private String cnpjOf(String digits) {
        return digits.replaceFirst("(\\d{2})(\\d{3})(\\d{3})(\\d{4})(\\d{2})", "$1.$2.$3/$4-$5");
    }

    private String money(BigDecimal value) {
        return new DecimalFormat("R$ #,##0.00", DecimalFormatSymbols.getInstance(BRAZIL)).format(value);
    }

    private String amount(Integer value) {
        return new DecimalFormat("#,##0", DecimalFormatSymbols.getInstance(BRAZIL)).format(value);
    }

    private String index(BigDecimal value) {
        return new DecimalFormat("0.00", DecimalFormatSymbols.getInstance(BRAZIL)).format(value);
    }

}

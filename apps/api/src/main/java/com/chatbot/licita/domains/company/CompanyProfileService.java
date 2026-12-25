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
import java.util.Locale;
import java.util.stream.Collectors;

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
    public String describe() {
        LocalDate today = LocalDate.now(clock);

        return describe("Data de hoje: " + today.format(DATE), today);
    }

    @Transactional(readOnly = true)
    public String describeOn(LocalDate date) {
        return describe("Data da conferência: " + date.format(DATE), date);
    }

    @Transactional(readOnly = true)
    public String identification() {
        CompanyProfileEntity profile = companyProfileRepository.findFirstBy()
                .orElseThrow();

        return registrationOf(profile);
    }

    @Transactional(readOnly = true)
    public MinimumProfits minimumProfits() {
        return companyProfileRepository.findFirstBy()
                .map(profile -> new MinimumProfits(profile.getStaffingMinimumProfit(), profile.getSoftwareMinimumProfit()))
                .orElseThrow();
    }

    private String describe(String dateLine, LocalDate date) {
        CompanyProfileEntity profile = companyProfileRepository.findFirstBy()
                .orElseThrow();

        return String.join("\n\n",
                dateLine,
                identificationOf(profile),
                balanceOf(profile),
                "CNAEs:\n" + cnaes(),
                "Certidões:\n" + certificates(date),
                "Atestados de capacidade técnica:\n" + attestations());
    }

    private String identificationOf(CompanyProfileEntity profile) {
        return """
                Empresa: %s
                Funcionários: %d
                Receita anual: %s
                Regime tributário: %s
                Microempresa ou empresa de pequeno porte: %s"""
                .formatted(registrationOf(profile),
                        profile.getEmployees(), money(profile.getAnnualRevenue()), profile.getTaxRegime(),
                        profile.getSmallBusiness() ? "sim" : "não");
    }

    private String registrationOf(CompanyProfileEntity profile) {
        return "%s, CNPJ %s, %s/%s"
                .formatted(profile.getLegalName(), cnpjOf(profile.getCnpj()), profile.getCity(), profile.getState());
    }

    private String balanceOf(CompanyProfileEntity profile) {
        return """
                Balanço do exercício de %d:
                - Liquidez geral: %s
                - Solvência geral: %s
                - Liquidez corrente: %s
                - Patrimônio líquido: %s"""
                .formatted(profile.getBalanceYear(), index(profile.getGeneralLiquidity()), index(profile.getSolvency()),
                        index(profile.getCurrentLiquidity()), money(profile.getEquity()));
    }

    private String cnaes() {
        return cnaeRepository.findAllByOrderByMainDescCodeAsc()
                .stream()
                .map(cnae -> "- " + cnae.getCode() + (cnae.getMain() ? " (principal)" : " (secundário)") + ": " + cnae.getDescription())
                .collect(Collectors.joining("\n"));
    }

    private String certificates(LocalDate date) {
        return certificateRepository.findAllByOrderByExpiresOnAsc()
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
        return attestationRepository.findAllByOrderByClientNameAsc()
                .stream()
                .map(attestation -> "- " + attestation.getClientName() + " (cliente privado): " + attestation.getService()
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

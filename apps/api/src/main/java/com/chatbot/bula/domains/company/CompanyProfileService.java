package com.chatbot.bula.domains.company;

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
        CompanyProfileEntity profile = companyProfileRepository.findFirstBy()
                .orElseThrow();

        return String.join("\n\n",
                "Data de hoje: " + today.format(DATE),
                identificationOf(profile),
                balanceOf(profile),
                "CNAEs:\n" + cnaes(),
                "Certidões:\n" + certificates(today),
                "Atestados de capacidade técnica:\n" + attestations());
    }

    private String identificationOf(CompanyProfileEntity profile) {
        return """
                Empresa: %s, CNPJ %s, %s/%s
                Funcionários: %d
                Receita anual: %s
                Regime tributário: %s
                Microempresa ou empresa de pequeno porte: %s"""
                .formatted(profile.getLegalName(), cnpjOf(profile.getCnpj()), profile.getCity(), profile.getState(),
                        profile.getEmployees(), money(profile.getAnnualRevenue()), profile.getTaxRegime(),
                        profile.getSmallBusiness() ? "sim" : "não");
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

    private String certificates(LocalDate today) {
        return certificateRepository.findAllByOrderByExpiresOnAsc()
                .stream()
                .map(certificate -> "- " + certificate.getName() + " (" + certificate.getIssuer() + "): validade "
                        + certificate.getExpiresOn().format(DATE) + ", " + situationOf(certificate.getExpiresOn(), today))
                .collect(Collectors.joining("\n"));
    }

    private String situationOf(LocalDate expiresOn, LocalDate today) {
        long days = ChronoUnit.DAYS.between(today, expiresOn);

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

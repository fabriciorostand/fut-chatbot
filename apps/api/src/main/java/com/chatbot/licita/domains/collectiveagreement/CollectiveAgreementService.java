package com.chatbot.licita.domains.collectiveagreement;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CollectiveAgreementService {

    private static final Locale BRAZIL = Locale.forLanguageTag("pt-BR");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final CollectiveAgreementRepository collectiveAgreementRepository;
    private final Clock clock;

    @Transactional(readOnly = true)
    public String name() {
        return current().getName();
    }

    @Transactional(readOnly = true)
    public List<FloorEntity> floorsInForce() {
        return List.copyOf(inForce(current().getFloors(), FloorEntity::getRole, FloorEntity::getEffectiveFrom));
    }

    @Transactional(readOnly = true)
    public String describe() {
        CollectiveAgreementEntity agreement = current();
        Collection<BenefitEntity> benefits = inForce(agreement.getBenefits(), BenefitEntity::getName, BenefitEntity::getEffectiveFrom);

        return """
                Convenção coletiva: %s, registro %s
                Estado em que vale: %s
                Vigência: %s a %s

                Pisos salariais por mês, proporcionais às horas em jornadas menores:
                %s

                Benefícios:
                %s"""
                .formatted(agreement.getName(), agreement.getRegistration(), agreement.getState(),
                        agreement.getStartsOn().format(DATE), agreement.getEndsOn().format(DATE),
                        linesOf(floorsInForce(), this::describe),
                        linesOf(benefits, this::describe));
    }

    private CollectiveAgreementEntity current() {
        return collectiveAgreementRepository.findFirstByOrderByStartsOnDesc()
                .orElseThrow();
    }

    private <T> Collection<T> inForce(List<T> values, Function<T, String> name, Function<T, LocalDate> effectiveFrom) {
        LocalDate today = LocalDate.now(clock);
        Map<String, T> lastByName = new LinkedHashMap<>();
        values.stream()
                .filter(value -> !effectiveFrom.apply(value).isAfter(today))
                .forEach(value -> lastByName.put(name.apply(value), value));

        return lastByName.values();
    }

    private String describe(FloorEntity floor) {
        return "%s: %s para %d horas por semana, %s"
                .formatted(floor.getRole(), money(floor.getMonthlySalary()), floor.getWeeklyHours(), situationOf(floor.getEffectiveFrom()));
    }

    private String describe(BenefitEntity benefit) {
        return "%s: %s %s, %s"
                .formatted(benefit.getName(), money(benefit.getAmount()), benefit.getUnit(), situationOf(benefit.getEffectiveFrom()));
    }

    private String situationOf(LocalDate effectiveFrom) {
        int currentYear = LocalDate.now(clock).getYear();
        String situation = "em vigor desde " + effectiveFrom.format(DATE);

        return effectiveFrom.getYear() < currentYear
                ? situation + " (o reajuste de " + currentYear + " ainda não foi cadastrado)"
                : situation;
    }

    private <T> String linesOf(Collection<T> values, Function<T, String> describer) {
        return values.stream()
                .map(value -> "- " + describer.apply(value))
                .collect(Collectors.joining("\n"));
    }

    private String money(BigDecimal value) {
        return new DecimalFormat("R$ #,##0.00", DecimalFormatSymbols.getInstance(BRAZIL)).format(value);
    }

}

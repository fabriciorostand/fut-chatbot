package com.chatbot.licita.domains.biddingresult;

import com.chatbot.licita.domains.biddingresult.pncp.PncpPurchase;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

@Component
public class BiddingOutcomeDescription {

    private static final Locale BRAZIL = Locale.forLanguageTag("pt-BR");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    public String describe(BiddingOutcome outcome) {
        if (outcome.status() == OutcomeStatus.SEVERAL) {
            return outcome.status().getDescription() + "\n\nCertames encontrados:\n" + optionsOf(outcome.options());
        }

        if (outcome.status() == OutcomeStatus.INCOMPLETE) {
            return outcome.status().getDescription() + " Falta o usuário informar: " + String.join(", ", outcome.missing()) + ".";
        }

        if (!outcome.isPublished()) {
            return outcome.status().getDescription();
        }

        return """
                %s

                Total de todos os vencedores: %s

                Vencedores:
                %s

                Itens:
                %s""".formatted(
                outcome.status().getDescription(),
                money(totalOf(outcome.results())),
                winnersOf(outcome.results()),
                itemsOf(outcome.results()));
    }

    private String optionsOf(List<PncpPurchase> options) {
        return options.stream()
                .map(this::describeOption)
                .collect(Collectors.joining("\n"));
    }

    private String describeOption(PncpPurchase option) {
        return "- " + option.modality() + " " + option.number() + "/" + option.year()
                + ", unidade " + option.unit().name() + " (" + option.unit().state() + ")"
                + ", PNCP " + option.controlNumber() + ": " + option.object();
    }

    public String winnersOf(List<BiddingResultEntity> results) {
        Map<String, List<BiddingResultEntity>> resultsByWinner = results.stream()
                .collect(Collectors.groupingBy(BiddingResultEntity::getWinnerDocument, LinkedHashMap::new, Collectors.toList()));

        return resultsByWinner.values()
                .stream()
                .map(this::describeWinner)
                .collect(Collectors.joining("\n"));
    }

    private String describeWinner(List<BiddingResultEntity> results) {
        BiddingResultEntity first = results.get(0);
        String items = results.stream()
                .map(result -> String.valueOf(result.getItemNumber()))
                .collect(Collectors.joining(", "));

        return "- " + first.getWinnerName()
                + " (CNPJ " + formatted(first.getWinnerDocument()) + "): total " + money(totalOf(results))
                + ", itens " + items
                + ", resultado de " + first.getResultDate().format(DATE);
    }

    private String itemsOf(List<BiddingResultEntity> results) {
        return results.stream()
                .map(this::describeItem)
                .collect(Collectors.joining("\n"));
    }

    private String describeItem(BiddingResultEntity result) {
        return "- Item " + result.getItemNumber() + ", " + result.getItemDescription()
                + ": vencedor " + result.getWinnerName()
                + ", quantidade " + format("#,##0.####", result.getQuantity())
                + ", valor unitário " + money(result.getUnitPrice())
                + ", total " + money(result.getTotalPrice());
    }

    private BigDecimal totalOf(List<BiddingResultEntity> results) {
        return results.stream()
                .map(BiddingResultEntity::getTotalPrice)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private String formatted(String document) {
        return document.replaceFirst("^(\\d{2})(\\d{3})(\\d{3})(\\d{4})(\\d{2})$", "$1.$2.$3/$4-$5");
    }

    private String money(BigDecimal value) {
        return format("R$ #,##0.00##", value);
    }

    private String format(String pattern, BigDecimal value) {
        return new DecimalFormat(pattern, DecimalFormatSymbols.getInstance(BRAZIL)).format(value);
    }

}

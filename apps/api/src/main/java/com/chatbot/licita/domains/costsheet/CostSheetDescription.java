package com.chatbot.licita.domains.costsheet;

import com.chatbot.licita.domains.collectiveagreement.FloorEntity;
import com.chatbot.licita.domains.company.MinimumProfits;
import com.chatbot.licita.domains.uploadedfile.UploadedFileEntity;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class CostSheetDescription {

    private static final Locale BRAZIL = Locale.forLanguageTag("pt-BR");
    private static final String BELOW_HALF = " e abaixo da metade dele, o que é indício de preço inexequível em órgão federal, ou em estado e município "
            + "que use repasse da União (IN SEGES/ME 73/2022, art. 34). Não desclassifica sozinho, mas a empresa precisa provar que consegue executar";
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    public String of(CostSheetEntity costSheet) {
        int months = costSheet.getContractMonths();

        return String.join("\n\n",
                headerOf(costSheet),
                totalsOf(costSheet),
                "Mão de obra:\n" + linesOf(costSheet.getRoles(), role -> describe(role, months)),
                "Outros custos:\n" + linesOf(costSheet.getItems(), item -> describe(item, months)),
                "Impostos sobre o preço:\n" + linesOf(costSheet.getTaxes(), tax -> tax.name() + ": " + percentage(tax.rate())));
    }

    public String teamOf(CostSheetEntity costSheet) {
        return linesOf(costSheet.getRoles(), role -> "%s: quantidade %d, jornada de %d horas por semana"
                .formatted(role.name(), role.quantity(), role.weeklyHours()));
    }

    public String comparedWithFloors(CostSheetEntity costSheet, List<FloorEntity> floors) {
        return "Salários comparados com cada piso da convenção, na jornada do cargo:\n"
                + linesOf(costSheet.getRoles(), role -> compare(role, floors));
    }

    public String bidsOf(CostSheetEntity costSheet, MinimumProfits minimumProfits, BigDecimal estimatedValue) {
        return bidsOf(costSheet, "Preço atual da proposta", minimumProfits, estimatedValue);
    }

    public String teamSimulationOf(CostSheetEntity costSheet, CostSheetEntity simulated, MinimumProfits minimumProfits, BigDecimal estimatedValue) {
        return """
                Certame: %s

                Equipe simulada:
                %s

                Só a mão de obra mudou. Os outros custos continuam em %s.
                Preço da proposta sem a mudança: %s

                %s"""
                .formatted(biddingOf(costSheet.getUploadedFile()), teamOf(simulated), money(costSheet.otherCosts()), money(costSheet.price()),
                        bidsOf(simulated, "Preço da proposta com a mudança", minimumProfits, estimatedValue));
    }

    private String bidsOf(CostSheetEntity costSheet, String priceLabel, MinimumProfits minimumProfits, BigDecimal estimatedValue) {
        return """
                Lances para todo o contrato:
                - Menor lance em alocação de mão de obra (lucro mínimo de %s): %s
                - Menor lance em projeto de software (lucro mínimo de %s): %s
                - Ponto de equilíbrio (lucro zero): %s
                - %s: %s
                - Valor estimado no edital: %s"""
                .formatted(percentage(minimumProfits.staffing()), bid(costSheet.priceWithProfit(minimumProfits.staffing()), estimatedValue),
                        percentage(minimumProfits.software()), bid(costSheet.priceWithProfit(minimumProfits.software()), estimatedValue),
                        bid(costSheet.priceWithProfit(BigDecimal.ZERO), estimatedValue),
                        priceLabel, bid(costSheet.price(), estimatedValue),
                        estimateOf(costSheet, estimatedValue));
    }

    public String simulationOf(CostSheetEntity costSheet, BigDecimal bid, MinimumProfits minimumProfits, BigDecimal estimatedValue) {
        return """
                Certame: %s
                - Lance simulado para todo o contrato: %s
                - Resultado: %s
                - Lucro mínimo: %s em alocação de mão de obra, %s em projeto de software"""
                .formatted(biddingOf(costSheet.getUploadedFile()), bid(bid, estimatedValue), resultAt(costSheet, bid),
                        percentage(minimumProfits.staffing()), percentage(minimumProfits.software()));
    }

    public String bidWithProfit(CostSheetEntity costSheet, BigDecimal profitRate, BigDecimal estimatedValue) {
        return """
                Certame: %s
                - Lance para todo o contrato com lucro de %s do preço: %s"""
                .formatted(biddingOf(costSheet.getUploadedFile()), percentage(profitRate),
                        bid(costSheet.priceWithProfit(profitRate), estimatedValue));
    }

    private String bid(BigDecimal price, BigDecimal estimatedValue) {
        if (estimatedValue == null) {
            return money(price);
        }

        BigDecimal difference = price.subtract(estimatedValue);
        String position = difference.signum() > 0 ? "acima" : "abaixo";
        String comparison = difference.signum() == 0 ? "igual ao valor estimado" : money(difference.abs()) + " " + position + " do valor estimado";

        boolean belowHalf = price.multiply(BigDecimal.valueOf(2)).compareTo(estimatedValue) < 0;

        return money(price) + ", " + comparison + (belowHalf ? BELOW_HALF : "");
    }

    private String estimateOf(CostSheetEntity costSheet, BigDecimal estimatedValue) {
        if (estimatedValue == null) {
            return "não informado";
        }

        return "%s; nesse preço, %s".formatted(money(estimatedValue), resultAt(costSheet, estimatedValue));
    }

    private String resultAt(CostSheetEntity costSheet, BigDecimal price) {
        BigDecimal profit = costSheet.profitAt(price);
        BigDecimal margin = profit.divide(price, 4, RoundingMode.HALF_UP);

        return "%s de %s (%s do preço)"
                .formatted(profit.signum() < 0 ? "prejuízo" : "lucro", money(profit.abs()), percentage(margin.abs()));
    }

    private String compare(CostSheetRole role, List<FloorEntity> floors) {
        return floors.stream()
                .map(floor -> "\n  - " + floor.getRole() + ": " + compare(role, floor.salaryFor(role.weeklyHours())))
                .collect(Collectors.joining("", role.name() + ", salário " + money(role.salary()) + ":", ""));
    }

    private String compare(CostSheetRole role, BigDecimal floorSalary) {
        BigDecimal difference = role.salary().subtract(floorSalary);
        String position = difference.signum() < 0 ? "abaixo" : "acima";
        String comparison = difference.signum() == 0 ? "salário igual ao piso" : "salário " + money(difference.abs()) + " " + position;

        return "piso de %s para %d horas, %s".formatted(money(floorSalary), role.weeklyHours(), comparison);
    }

    private String headerOf(CostSheetEntity costSheet) {
        return """
                Planilha de custos: %s
                Certame: %s
                Meses de contrato: %d
                Convenção coletiva: %s
                Regime tributário: %s
                Data-base: %s"""
                .formatted(costSheet.getUploadedFile().getName(), biddingOf(costSheet.getUploadedFile()), costSheet.getContractMonths(),
                        costSheet.getCollectiveAgreement(), costSheet.getTaxRegime(),
                        costSheet.getBaseDate() == null ? "não informada" : costSheet.getBaseDate().format(DATE));
    }

    private String biddingOf(UploadedFileEntity uploadedFile) {
        if (uploadedFile.getBidding() == null) {
            return "não identificado";
        }

        return uploadedFile.getBidding().label() + ", objeto: " + uploadedFile.getBidding().getObject();
    }

    private String totalsOf(CostSheetEntity costSheet) {
        return """
                Totais para todo o contrato:
                - Mão de obra: %s
                - Outros custos: %s
                - Custo direto (mão de obra + outros custos): %s
                - Despesas administrativas (%s do custo direto): %s
                - Impostos: %s
                - Lucro (%s do preço): %s
                - Preço total da proposta: %s"""
                .formatted(money(costSheet.laborCost()), money(costSheet.otherCosts()), money(costSheet.directCost()),
                        percentage(costSheet.getAdministrativeRate()), money(costSheet.administrativeCost()),
                        money(costSheet.taxCost()),
                        percentage(costSheet.getProfitRate()), money(costSheet.profit()),
                        money(costSheet.price()));
    }

    private String describe(CostSheetRole role, int months) {
        return "%s: quantidade %d, jornada de %d horas por semana, salário %s, adicionais %s, encargos %s, benefícios por posto ao mês %s, rescisão %s, reposição %s, custo por posto ao mês %s, total no contrato %s"
                .formatted(role.name(), role.quantity(), role.weeklyHours(), money(role.salary()), money(role.allowances()), percentage(role.chargesRate()),
                        money(role.benefits()), percentage(role.severanceRate()), percentage(role.replacementRate()),
                        money(role.monthlyCost()), money(role.totalCost(months)));
    }

    private String describe(CostSheetItem item, int months) {
        return "%s: quantidade %s, valor unitário %s, cobrança %s, total no contrato %s"
                .formatted(item.description(), format("#,##0.######", item.quantity()), format("R$ #,##0.00####", item.unitValue()),
                        item.recurrence() == CostRecurrence.MONTHLY ? "mensal" : "única", money(item.totalCost(months)));
    }

    private <T> String linesOf(List<T> values, Function<T, String> describer) {
        if (values.isEmpty()) {
            return "- nenhum";
        }

        return values.stream()
                .map(value -> "- " + describer.apply(value))
                .collect(Collectors.joining("\n"));
    }

    private String money(BigDecimal value) {
        return format("R$ #,##0.00", value);
    }

    private String percentage(BigDecimal value) {
        return format("0.00##%", value);
    }

    private String format(String pattern, BigDecimal value) {
        return new DecimalFormat(pattern, DecimalFormatSymbols.getInstance(BRAZIL)).format(value);
    }

}

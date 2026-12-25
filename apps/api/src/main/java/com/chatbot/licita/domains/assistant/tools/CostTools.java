package com.chatbot.licita.domains.assistant.tools;

import com.chatbot.licita.domains.chat.ChatRequestContext;
import com.chatbot.licita.domains.collectiveagreement.CollectiveAgreementService;
import com.chatbot.licita.domains.costsheet.CostSheetService;
import com.chatbot.licita.domains.costsheet.DescribedCostSheet;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

@Component
@RequiredArgsConstructor
public class CostTools implements AssistantTool {

    private static final String NO_COST_SHEET = "Nenhuma planilha de custos foi enviada nesta conversa.";

    private final CostSheetService costSheetService;
    private final CollectiveAgreementService collectiveAgreementService;

    @Tool(description = "Traz as planilhas de custos da nossa empresa enviadas na conversa, cada uma com seu número: cargos, salários, custos, impostos, preço, "
            + "menor lance, ponto de equilíbrio e comparação com o valor estimado e com os pisos salariais. "
            + "Traz também a convenção coletiva cadastrada, com pisos e benefícios.")
    public String readCosts(ToolContext toolContext) {
        ChatRequestContext chatRequest = ChatRequestContext.of(toolContext);
        chatRequest.showProgress("Consultando os custos");
        chatRequest.setCollectiveAgreement(collectiveAgreementService.name());

        List<DescribedCostSheet> costSheets = costSheetsIn(chatRequest);

        if (costSheets.size() == 1) {
            chatRequest.addBidding(costSheets.get(0).uploadedFile().getBidding());
        }

        return describe(costSheets) + "\n\n" + collectiveAgreementService.describe();
    }

    @Tool(description = "Calcula o lucro ou o prejuízo da nossa empresa se o lance for o valor informado, com os custos de cada planilha da conversa.")
    public String simulateBid(@ToolParam(description = "Valor do lance em reais para todo o contrato, como 80000.00") BigDecimal bid,
                              ToolContext toolContext) {
        ChatRequestContext chatRequest = ChatRequestContext.of(toolContext);
        chatRequest.showProgress("Simulando o lance");

        if (costSheetsIn(chatRequest).isEmpty()) {
            return NO_COST_SHEET;
        }

        return costSheetService.simulateBid(chatRequest.getChatId(), bid);
    }

    @Tool(description = "Calcula o lance que dá à nossa empresa o lucro informado, com os custos de cada planilha da conversa.")
    public String bidWithProfit(@ToolParam(description = "Lucro desejado, em percentual do preço, como 10") BigDecimal profitPercentage,
                                ToolContext toolContext) {
        ChatRequestContext chatRequest = ChatRequestContext.of(toolContext);
        chatRequest.showProgress("Calculando o lance");

        if (costSheetsIn(chatRequest).isEmpty()) {
            return NO_COST_SHEET;
        }

        return costSheetService.bidWithProfit(chatRequest.getChatId(), profitPercentage.movePointLeft(2));
    }

    @Tool(description = "Recalcula o preço e os lances de uma planilha com outra quantidade de profissionais, sem alterar a planilha. "
            + "Serve para perguntas como: e se eu tirar um analista?")
    public String simulateTeam(@ToolParam(description = "Número da planilha, como 1") int costSheet,
                               @ToolParam(description = "Só os cargos que mudam, com o nome copiado da planilha e a nova quantidade total de profissionais. "
                                       + "Use 0 para retirar o cargo") List<RoleQuantity> roles,
                               ToolContext toolContext) {
        ChatRequestContext chatRequest = ChatRequestContext.of(toolContext);
        chatRequest.showProgress("Simulando a mudança na equipe");
        costSheetsIn(chatRequest);

        Map<String, Integer> quantitiesByRole = roles.stream()
                .collect(Collectors.toMap(RoleQuantity::role, RoleQuantity::quantity, (first, second) -> second));

        return costSheetService.simulateTeam(chatRequest.getChatId(), costSheet, quantitiesByRole);
    }

    private List<DescribedCostSheet> costSheetsIn(ChatRequestContext chatRequest) {
        List<DescribedCostSheet> costSheets = costSheetService.currentInChat(chatRequest.getChatId());
        costSheets.stream()
                .map(costSheet -> costSheet.uploadedFile().getName())
                .forEach(chatRequest.getCostSheets()::add);

        return costSheets;
    }

    private String describe(List<DescribedCostSheet> costSheets) {
        if (costSheets.isEmpty()) {
            return NO_COST_SHEET;
        }

        return IntStream.range(0, costSheets.size())
                .mapToObj(position -> "# Planilha " + (position + 1) + "\n" + costSheets.get(position).description())
                .collect(Collectors.joining("\n\n"));
    }

}

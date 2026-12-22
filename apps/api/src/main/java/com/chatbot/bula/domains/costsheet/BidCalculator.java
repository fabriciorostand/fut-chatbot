package com.chatbot.bula.domains.costsheet;

import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class BidCalculator {

    public static final String CHAT_ID = "chatId";

    private final CostSheetService costSheetService;

    @Tool(description = "Calcula o lucro ou o prejuízo da nossa empresa se o lance for o valor informado, com os custos de cada planilha da conversa.")
    public String simulateBid(@ToolParam(description = "Valor do lance em reais para todo o contrato, como 80000.00") BigDecimal bid,
                              ToolContext toolContext) {
        return costSheetService.simulateBid(chatIdOf(toolContext), bid);
    }

    @Tool(description = "Calcula o lance que dá à nossa empresa o lucro informado, com os custos de cada planilha da conversa.")
    public String bidWithProfit(@ToolParam(description = "Lucro desejado, em percentual do preço, como 10") BigDecimal profitPercentage,
                                ToolContext toolContext) {
        return costSheetService.bidWithProfit(chatIdOf(toolContext), profitPercentage.movePointLeft(2));
    }

    private UUID chatIdOf(ToolContext toolContext) {
        return (UUID) toolContext.getContext().get(CHAT_ID);
    }

}

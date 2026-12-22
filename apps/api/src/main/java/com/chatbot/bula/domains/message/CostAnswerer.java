package com.chatbot.bula.domains.message;

import com.chatbot.bula.domains.bidding.BiddingEntity;
import com.chatbot.bula.domains.chat.ChatRequestContext;
import com.chatbot.bula.domains.collectiveagreement.CollectiveAgreementService;
import com.chatbot.bula.domains.costsheet.BidCalculator;
import com.chatbot.bula.domains.costsheet.CostSheetService;
import com.chatbot.bula.domains.costsheet.DescribedCostSheet;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class CostAnswerer {

    private final ChatClient costsChatClient;
    private final CostSheetService costSheetService;
    private final CollectiveAgreementService collectiveAgreementService;
    private final BidCalculator bidCalculator;
    private final AnswerStream answerStream;

    public Flux<String> answer(ChatRequestContext context, String question) {
        List<DescribedCostSheet> costSheets = costSheetService.currentInChat(context.getChatId());
        costSheets.stream()
                .map(costSheet -> costSheet.uploadedFile().getName())
                .forEach(context.getCostSheets()::add);

        if (costSheets.size() == 1) {
            addBidding(context, costSheets.get(0).uploadedFile().getBidding());
        }

        context.setCollectiveAgreement(collectiveAgreementService.name());

        ChatClient.ChatClientRequestSpec prompt = costsChatClient.prompt()
                .system(system -> system
                        .param("costSheets", describe(costSheets))
                        .param("collectiveAgreement", collectiveAgreementService.describe()))
                .user(question)
                .tools(bidCalculator)
                .toolContext(Map.of(BidCalculator.CHAT_ID, context.getChatId()));

        return answerStream.tokensOf(prompt, context, documents -> {});
    }

    private void addBidding(ChatRequestContext context, BiddingEntity bidding) {
        if (bidding != null) {
            context.getBiddings().add(bidding);
        }
    }

    private String describe(List<DescribedCostSheet> costSheets) {
        if (costSheets.isEmpty()) {
            return "nenhuma planilha enviada nesta conversa";
        }

        return costSheets.stream()
                .map(DescribedCostSheet::description)
                .collect(Collectors.joining("\n\n---\n\n"));
    }

}

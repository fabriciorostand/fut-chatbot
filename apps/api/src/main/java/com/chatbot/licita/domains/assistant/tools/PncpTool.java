package com.chatbot.licita.domains.assistant.tools;

import com.chatbot.licita.domains.biddingresult.BiddingOutcome;
import com.chatbot.licita.domains.biddingresult.BiddingOutcomeDescription;
import com.chatbot.licita.domains.biddingresult.BiddingResultService;
import com.chatbot.licita.domains.biddingresult.OutcomeStatus;
import com.chatbot.licita.domains.biddingresult.subagent.PncpSubagent;
import com.chatbot.licita.domains.chat.ChatRequestContext;
import com.chatbot.licita.domains.uploadedfile.BiddingFiles;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@RequiredArgsConstructor
public class PncpTool implements AssistantTool {

    private final BiddingResultService biddingResultService;
    private final BiddingOutcomeDescription biddingOutcomeDescription;
    private final PncpSubagent pncpSubagent;

    @Tool(description = "Consulta no PNCP (Portal Nacional de Contratações Públicas) o resultado de uma licitação: vencedores, itens e preços. "
            + "Se a resposta pedir uma informação, procure na conversa e consulte de novo. Só pergunte ao usuário se ela não estiver lá.")
    public String searchPncp(
            @ToolParam(description = "O pedido em uma frase, com tudo que o usuário disse sobre a licitação, nesta mensagem ou antes: "
                    + "órgão, cidade, estado, modalidade, número e ano. Não inclua o que ele não disse.") String request,
            @ToolParam(required = false, description = BIDDING_NUMBER + ", quando for um deles") Integer bidding,
            ToolContext toolContext) {
        ChatRequestContext chatRequest = ChatRequestContext.of(toolContext);
        chatRequest.showProgress("Consultando o resultado no PNCP");

        if (bidding == null) {
            return pncpSubagent.consult(chatRequest, request);
        }

        return chatRequest.chooseBidding(bidding)
                .map(chosen -> resultOf(chosen, chatRequest))
                .orElse(UNKNOWN_BIDDING);
    }

    private String resultOf(BiddingFiles bidding, ChatRequestContext chatRequest) {
        BiddingOutcome outcome = Optional.ofNullable(bidding.bidding())
                .map(biddingResultService::outcomeOf)
                .orElse(BiddingOutcome.without(OutcomeStatus.NOT_FOUND));

        if (outcome.isPublished()) {
            chatRequest.addPublished(outcome.bidding());
        }

        return "Certame: " + bidding.description() + "\n\n" + biddingOutcomeDescription.describe(outcome);
    }

}

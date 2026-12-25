package com.chatbot.licita.domains.assistant.tools;

import com.chatbot.licita.domains.biddingresult.AskedBidding;
import com.chatbot.licita.domains.biddingresult.BiddingOutcome;
import com.chatbot.licita.domains.biddingresult.BiddingOutcomeDescription;
import com.chatbot.licita.domains.biddingresult.BiddingResultService;
import com.chatbot.licita.domains.biddingresult.OutcomeStatus;
import com.chatbot.licita.domains.chat.ChatRequestContext;
import com.chatbot.licita.domains.uploadedfile.BiddingFiles;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class ResultTools implements AssistantTool {

    private static final String PROGRESS = "Consultando o resultado no PNCP";

    private final BiddingResultService biddingResultService;
    private final BiddingOutcomeDescription biddingOutcomeDescription;

    @Tool(description = "Consulta no PNCP (Portal Nacional de Contratações Públicas) o resultado de um certame da lista da conversa: vencedores, itens e preços.")
    public String findResult(@ToolParam(description = BIDDING_NUMBER) int bidding, ToolContext toolContext) {
        ChatRequestContext chatRequest = ChatRequestContext.of(toolContext);
        chatRequest.showProgress(PROGRESS);

        return chatRequest.chooseBidding(bidding)
                .map(chosen -> resultOf(chosen, chatRequest))
                .orElse(UNKNOWN_BIDDING);
    }

    @Tool(description = "Consulta no PNCP (Portal Nacional de Contratações Públicas) o resultado de um certame que não está na lista da conversa: "
            + "vencedores, itens e preços. Informe só o que o usuário disse. A resposta diz o que falta para achar o certame.")
    public String findPublishedResult(
            @ToolParam(required = false, description = "Nomes do órgão: primeiro o nome oficial por extenso, sem sigla, depois o nome como o usuário escreveu. "
                    + "Prefeitura é cadastrada como Município de e a cidade") List<String> agencyNames,
            @ToolParam(required = false, description = "Uma palavra só para procurar o órgão: a cidade, a sigla ou a palavra mais marcante do nome") String agencyKeyword,
            @ToolParam(required = false, description = "Pregão, Pregão Eletrônico, Concorrência ou outra modalidade") String modality,
            @ToolParam(required = false, description = "Número e ano da licitação, como 12/2026") String number,
            @ToolParam(required = false, description = "Número de controle do PNCP, como 12345678000199-1-000012/2026. Basta ele quando for conhecido") String pncpNumber,
            ToolContext toolContext) {
        ChatRequestContext chatRequest = ChatRequestContext.of(toolContext);
        chatRequest.showProgress(PROGRESS);

        AskedBidding asked = new AskedBidding(agencyNames, agencyKeyword, modality, number, pncpNumber);
        BiddingOutcome outcome = biddingResultService.outcomeOf(asked);

        if (!outcome.isPublished()) {
            return describe(asked.description(), outcome);
        }

        chatRequest.addBidding(outcome.bidding());
        chatRequest.getPncpNumbers().add(outcome.bidding().getPncpNumber());

        return describe(outcome.bidding().description(), outcome);
    }

    private String resultOf(BiddingFiles bidding, ChatRequestContext chatRequest) {
        BiddingOutcome outcome = Optional.ofNullable(bidding.bidding())
                .map(biddingResultService::outcomeOf)
                .orElse(BiddingOutcome.without(OutcomeStatus.NOT_FOUND));

        if (outcome.isPublished()) {
            chatRequest.getPncpNumbers().add(bidding.bidding().getPncpNumber());
        }

        return describe(bidding.description(), outcome);
    }

    private String describe(String bidding, BiddingOutcome outcome) {
        return "Certame: " + bidding + "\n\n" + biddingOutcomeDescription.describe(outcome);
    }

}

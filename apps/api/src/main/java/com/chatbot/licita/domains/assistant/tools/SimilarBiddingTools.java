package com.chatbot.licita.domains.assistant.tools;

import com.chatbot.licita.domains.bidding.BiddingEntity;
import com.chatbot.licita.domains.bidding.similar.SimilarBiddingDescription;
import com.chatbot.licita.domains.bidding.similar.SimilarBiddingFinder;
import com.chatbot.licita.domains.chat.ChatRequestContext;
import com.chatbot.licita.domains.uploadedfile.BiddingFiles;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class SimilarBiddingTools implements AssistantTool {

    private static final String PROGRESS = "Procurando certames parecidos";
    private static final String UNKNOWN_OBJECT = "O objeto desse certame não foi identificado. Procure pelo serviço ou produto.";

    private final SimilarBiddingFinder similarBiddingFinder;
    private final SimilarBiddingDescription similarBiddingDescription;

    @Tool(description = "Procura na base da empresa certames de um serviço ou produto, com objeto, valor estimado e vencedores.")
    public String findBiddingsAbout(@ToolParam(description = "Serviço ou produto, em poucas palavras, sem número, órgão ou data, como vigilância") String subject,
                                    ToolContext toolContext) {
        ChatRequestContext chatRequest = ChatRequestContext.of(toolContext);
        chatRequest.showProgress(PROGRESS);

        return find(subject, List.of(), chatRequest);
    }

    @Tool(description = "Procura na base da empresa outros certames parecidos com um certame da lista da conversa, com objeto, valor estimado e vencedores.")
    public String findBiddingsLike(@ToolParam(description = BIDDING_NUMBER) int bidding, ToolContext toolContext) {
        ChatRequestContext chatRequest = ChatRequestContext.of(toolContext);
        chatRequest.showProgress(PROGRESS);

        return chatRequest.chooseBidding(bidding)
                .map(chosen -> findLike(chosen, chatRequest))
                .orElse(UNKNOWN_BIDDING);
    }

    private String findLike(BiddingFiles bidding, ChatRequestContext chatRequest) {
        if (bidding.bidding() == null || bidding.bidding().getObject() == null) {
            return UNKNOWN_OBJECT;
        }

        return find(bidding.bidding().getObject(), List.of(bidding.bidding().getId()), chatRequest);
    }

    private String find(String subject, List<UUID> excludedIds, ChatRequestContext chatRequest) {
        List<BiddingEntity> similar = similarBiddingFinder.find(subject, excludedIds);

        similar.forEach(chatRequest::addBidding);
        similar.stream()
                .map(BiddingEntity::getPncpNumber)
                .filter(Objects::nonNull)
                .forEach(chatRequest.getPncpNumbers()::add);

        return similarBiddingDescription.describe(similar);
    }

}

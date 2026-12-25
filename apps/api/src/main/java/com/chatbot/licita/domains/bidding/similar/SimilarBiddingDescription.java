package com.chatbot.licita.domains.bidding.similar;

import com.chatbot.licita.domains.bidding.BiddingEntity;
import com.chatbot.licita.domains.biddingresult.BiddingOutcomeDescription;
import com.chatbot.licita.domains.biddingresult.BiddingResultEntity;
import com.chatbot.licita.domains.biddingresult.BiddingResultRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class SimilarBiddingDescription {

    private static final Locale BRAZIL = Locale.forLanguageTag("pt-BR");

    private final BiddingResultRepository biddingResultRepository;
    private final BiddingOutcomeDescription biddingOutcomeDescription;

    public String describe(List<BiddingEntity> biddings) {
        if (biddings.isEmpty()) {
            return "Nenhum certame parecido foi encontrado na base.";
        }

        return biddings.stream()
                .map(this::describe)
                .collect(Collectors.joining("\n"));
    }

    private String describe(BiddingEntity bidding) {
        return "- " + bidding.label()
                + "\n  Objeto: " + bidding.getObject()
                + estimatedValueOf(bidding)
                + winnersOf(bidding);
    }

    private String estimatedValueOf(BiddingEntity bidding) {
        if (bidding.getEstimatedValue() == null) {
            return "\n  Valor estimado: não está na base";
        }

        return "\n  Valor estimado: " + String.format(BRAZIL, "R$ %,.2f", bidding.getEstimatedValue());
    }

    private String winnersOf(BiddingEntity bidding) {
        List<BiddingResultEntity> results = biddingResultRepository.findAllByBiddingIdOrderByItemNumber(bidding.getId());

        if (results.isEmpty()) {
            return "\n  Vencedores: não estão na base";
        }

        return "\n  Vencedores:\n" + biddingOutcomeDescription.winnersOf(results)
                .indent(2)
                .stripTrailing();
    }

}

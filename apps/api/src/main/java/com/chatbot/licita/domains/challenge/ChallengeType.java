package com.chatbot.licita.domains.challenge;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ChallengeType {

    IMPUGNATION("impugnação"),
    CLARIFICATION("pedido de esclarecimento");

    private final String label;

}

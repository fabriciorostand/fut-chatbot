package com.chatbot.licita.domains.clause;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum RiskLevel {

    ILLEGAL_SIGN("Indício de ilegalidade"),
    HEAVY("Pesada"),
    NORMAL("Normal");

    private final String label;

}

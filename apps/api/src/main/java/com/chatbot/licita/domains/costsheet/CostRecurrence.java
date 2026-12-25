package com.chatbot.licita.domains.costsheet;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum CostRecurrence {

    MONTHLY("Mensal"),
    ONE_TIME("Único");

    private final String label;

    public static CostRecurrence of(String label) {
        return MONTHLY.label.equals(label) ? MONTHLY : ONE_TIME;
    }

}

package com.chatbot.licita.evals;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum FailureCause {

    RETRIEVAL("busca"),
    GENERATION("geração");

    private final String label;

}

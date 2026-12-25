package com.chatbot.licita.domains.requirement;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ProofMoment {

    HABILITATION("Na habilitação"),
    CONTRACT("Na contratação"),
    NOT_INFORMED("Não informado");

    private final String label;

}

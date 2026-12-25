package com.chatbot.licita.domains.requirement;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum RequirementCategory {

    PARTICIPATION("Condições de participação"),
    LEGAL_QUALIFICATION("Habilitação jurídica"),
    TAX_AND_LABOR("Habilitação fiscal, social e trabalhista"),
    ECONOMIC_FINANCIAL("Qualificação econômico-financeira"),
    TECHNICAL("Qualificação técnica"),
    DECLARATIONS("Declarações");

    private final String label;

}

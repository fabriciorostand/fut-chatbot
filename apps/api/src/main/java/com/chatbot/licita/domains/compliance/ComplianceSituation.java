package com.chatbot.licita.domains.compliance;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ComplianceSituation {

    MEETS("Atende"),
    FAILS("Não atende"),
    RESOLVABLE("Pendência resolvível"),
    NO_PROFILE_DATA("Sem dados no perfil"),
    NOT_APPLICABLE("Só declarar ou não se aplica");

    private final String label;

}

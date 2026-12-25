package com.chatbot.licita.domains.clause;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ClauseTopic {

    PENALTIES("Multas e sanções"),
    SERVICE_LEVELS("Glosas e níveis de serviço"),
    PAYMENT("Prazo de pagamento"),
    ADJUSTMENT("Reajuste"),
    CONTRACT_GUARANTEE("Garantia contratual"),
    TERMINATION("Rescisão"),
    DEADLINES("Prazos de início e entrega"),
    OBLIGATIONS("Responsabilidades e obrigações pesadas");

    private final String label;

}

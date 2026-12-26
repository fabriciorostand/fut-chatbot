package com.chatbot.licita.domains.biddingresult;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum OutcomeStatus {

    PUBLISHED("O resultado está publicado no PNCP."),
    WITHOUT_WINNER("O certame está no PNCP, mas ainda não há vencedor publicado."),
    NOT_FOUND("O certame não foi encontrado no PNCP pelo órgão, pela modalidade e pelo número. Ele pode estar lá com outro número, ou só em outro portal."),
    UNAVAILABLE("A consulta falhou porque o PNCP não está respondendo. Não sabemos se o resultado já saiu. Dá para tentar de novo daqui a alguns minutos."),
    IN_PERSON_UNAVAILABLE("O certame não foi encontrado entre os eletrônicos. Os presenciais não puderam ser consultados, porque o PNCP não está respondendo a essa parte. Não sabemos se ele é um deles. Dá para tentar de novo daqui a alguns minutos.");

    private final String description;

}

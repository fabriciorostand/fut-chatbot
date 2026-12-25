package com.chatbot.licita.domains.biddingresult;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum OutcomeStatus {

    PUBLISHED("O resultado está publicado no PNCP."),
    WITHOUT_WINNER("O certame está no PNCP, mas ainda não há vencedor publicado."),
    NOT_FOUND("O certame não foi encontrado no PNCP pelo órgão, pela modalidade e pelo número. Ele pode estar lá com outro número, ou só em outro portal."),
    SEVERAL("Encontramos no PNCP mais de um certame desse órgão com esse mesmo número. Mostre a lista abaixo e pergunte de qual deles é o resultado."),
    INCOMPLETE("Ainda não dá para procurar o certame no PNCP."),
    AGENCY_NOT_FOUND("O órgão não foi identificado no cadastro do PNCP: o nome pode ser outro, ou há mais de um órgão com esse nome. É preciso que o usuário informe o nome oficial completo do órgão ou o número de controle do PNCP, que aparece na página do certame no portal."),
    UNAVAILABLE("A consulta falhou porque o PNCP não está respondendo. Não sabemos se o resultado já saiu. Dá para tentar de novo daqui a alguns minutos.");

    private final String description;

}

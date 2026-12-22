package com.chatbot.bula.domains.message.classification;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum RequestCategory {

    LEGAL("responder dúvidas sobre leis e normas", true),
    DOCUMENT_QUESTION("consultar informações do edital ou do termo de referência", true),
    COMPANY_PROFILE("consultar os dados da empresa", true),
    REQUIREMENTS("analisar requisitos de habilitação", true),
    COMPLIANCE("conferir se a empresa atende aos requisitos de um certame", true),
    TEAM("montar a equipe exigida por um certame", true),
    CLAUSES_AND_RISKS("analisar cláusulas e riscos", true),
    INCONSISTENCIES("comparar o edital com o termo de referência", true),
    CHALLENGE("redigir impugnações e pedidos de esclarecimento", true),
    COSTS("consultar os custos e o preço da planilha", true),
    RECOMMENDATION("recomendar a participação em um certame", false),
    PAST_RESULTS("consultar resultados e propostas antigas", false),
    SIMILAR_BIDDINGS("encontrar certames semelhantes", false),
    OTHER("conversar sobre outros assuntos", true);

    private final String description;
    private final boolean available;

}

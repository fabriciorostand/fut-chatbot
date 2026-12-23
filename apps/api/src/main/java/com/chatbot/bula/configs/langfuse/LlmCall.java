package com.chatbot.bula.configs.langfuse;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum LlmCall {

    CLASSIFY_REQUEST("classificar-pedido"),
    REWRITE_QUESTION("reescrever-pergunta"),
    EXPAND_SEARCH("expandir-busca"),
    EXTRACT_REFERENCES("extrair-referencias"),
    ANSWER_QUESTION("gerar-resposta"),
    ANSWER_FILES("responder-arquivos"),
    FIND_FILE_SUBJECT("identificar-assunto"),
    ANSWER_FILE_QUESTION("responder-sobre-arquivos"),
    FIND_MENTIONED_BIDDINGS("identificar-certame"),
    FIND_PUBLISHED_BIDDING("localizar-certame-no-pncp"),
    FIND_SOUGHT_SUBJECT("identificar-assunto-procurado"),
    FIND_SIMILAR_BIDDINGS("encontrar-semelhantes"),
    ANSWER_COMPANY_QUESTION("responder-sobre-a-empresa"),
    ANSWER_REQUIREMENTS("responder-sobre-requisitos"),
    COMPARE_REQUIREMENTS("comparar-requisitos"),
    ANSWER_COMPLIANCE("responder-se-atende"),
    ANSWER_TEAM("responder-sobre-equipe"),
    ANSWER_CLAUSES("responder-sobre-clausulas"),
    ANSWER_INCONSISTENCIES("responder-sobre-inconsistencias"),
    ANSWER_COSTS("responder-sobre-custos"),
    ANSWER_RECOMMENDATION("recomendar-participacao"),
    ANSWER_RESULTS("responder-sobre-resultado"),
    ANSWER_SIMILAR_BIDDINGS("responder-sobre-semelhantes"),
    GENERATE_TITLE("gerar-titulo"),
    IDENTIFY_FILE("identificar-arquivo"),
    READ_WHOLE_FILE("ler-arquivo-inteiro"),
    READ_CLAUSES("ler-clausulas"),
    READ_INCONSISTENCIES("ler-inconsistencias"),
    EVALUATE_CLAUSES("avaliar-clausulas"),
    UNDERSTAND_CHALLENGE("entender-peticao"),
    READ_CHALLENGE_DEADLINE("ler-prazo-peticao"),
    DRAFT_CHALLENGE("redigir-peticao");

    public static final String PARAM = "llm.call";

    private final String label;

}

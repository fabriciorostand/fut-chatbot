package com.chatbot.licita.configs.langfuse;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum LlmCall {

    CONDUCT_CHAT("conduzir-conversa"),
    EXPAND_SEARCH("expandir-busca"),
    EXTRACT_REFERENCES("extrair-referencias"),
    FIND_PUBLISHED_BIDDING("localizar-certame-no-pncp"),
    FIND_SIMILAR_BIDDINGS("encontrar-semelhantes"),
    COMPARE_REQUIREMENTS("comparar-requisitos"),
    GENERATE_TITLE("gerar-titulo"),
    IDENTIFY_FILE("identificar-arquivo"),
    READ_WHOLE_FILE("ler-arquivo-inteiro"),
    READ_CLAUSES("ler-clausulas"),
    READ_INCONSISTENCIES("ler-inconsistencias"),
    EVALUATE_CLAUSES("avaliar-clausulas"),
    READ_CHALLENGE_DEADLINE("ler-prazo-peticao");

    public static final String PARAM = "llm.call";

    private final String label;

}

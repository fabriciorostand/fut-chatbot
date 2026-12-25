package com.chatbot.licita.domains.clause;

import java.util.List;

public record ReadClauses(

        String governingLaw,

        List<ReadClause> clauses

) {

    public ReadClauses {
        clauses = clauses == null ? List.of() : clauses;
    }

    public List<String> governingLaws() {
        return governingLaw == null ? List.of() : List.of(governingLaw);
    }

    public record ReadClause(String file, ClauseTopic topic, String description, int page) {
    }

}

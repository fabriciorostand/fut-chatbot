package com.chatbot.bula.evals;

import java.util.Arrays;
import java.util.List;

public record FileQuestionCase(

        String id,
        List<Turn> turns

) {

    public static final String DEFAULT_FILE = "edital-linhares.pdf";

    public List<String> filesOf(int turn) {
        boolean anyTurnSendsFiles = turns.stream()
                .anyMatch(each -> !each.files().isEmpty());

        if (!anyTurnSendsFiles && turn == 0) {
            return List.of(DEFAULT_FILE);
        }

        return turns.get(turn).files();
    }

    public record Turn(String question,
                       List<String> files,
                       List<String> expectedPages,
                       List<String> essentialTerms,
                       List<String> forbiddenTerms,
                       boolean expectsAbstention) {

        public Turn {
            files = files == null ? List.of() : files;
            forbiddenTerms = forbiddenTerms == null ? List.of() : forbiddenTerms;
        }

        public List<String> missingPages(List<String> sources) {
            return expectedPages.stream()
                    .filter(alternatives -> Arrays.stream(alternatives.split("\\|"))
                            .noneMatch(page -> sources.stream().anyMatch(source -> source.endsWith(", p. " + page) || source.equals(page))))
                    .toList();
        }

        public EvalTurn toEvalTurn() {
            EvalTurn.Flags flags = new EvalTurn.Flags(false, false, expectsAbstention, false);

            return new EvalTurn(question, "", flags, List.of(), essentialTerms, List.of(), forbiddenTerms);
        }

    }

}

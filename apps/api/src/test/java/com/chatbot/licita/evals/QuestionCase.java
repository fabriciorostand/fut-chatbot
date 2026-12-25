package com.chatbot.licita.evals;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

public record QuestionCase(

        String id,
        List<Turn> turns

) {

    public List<String> filesOf(int turn, List<String> defaultFiles) {
        boolean anyTurnSendsFiles = turns.stream()
                .anyMatch(each -> !each.files().isEmpty());

        if (!anyTurnSendsFiles && turn == 0) {
            return defaultFiles;
        }

        return turns.get(turn).files();
    }

    public boolean usesOnly(Set<String> allowedFiles, List<String> defaultFiles) {
        return IntStream.range(0, turns.size())
                .mapToObj(turn -> filesOf(turn, defaultFiles))
                .flatMap(List::stream)
                .allMatch(allowedFiles::contains);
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

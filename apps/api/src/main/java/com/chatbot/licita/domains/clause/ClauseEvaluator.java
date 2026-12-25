package com.chatbot.licita.domains.clause;

import com.chatbot.licita.rag.ProvisionIndex;
import com.chatbot.licita.rag.SourceFormatter;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.document.Document;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

@Component
@RequiredArgsConstructor
public class ClauseEvaluator {

    private static final int EXCERPTS_PER_CLAUSE = 3;
    private static final String NO_EXCERPTS = "Nenhum trecho de lei disponível.";

    private final ChatClient clausesEvaluationChatClient;
    private final ProvisionIndex provisionIndex;
    private final SourceFormatter sourceFormatter;

    public ReadEvaluations evaluate(List<ClauseEntity> clauses, List<String> laws) {
        return clausesEvaluationChatClient.prompt()
                .user("Trechos da lei do certame:\n" + excerptsOf(clauses, laws)
                        + "\n\nCláusulas:\n" + listOf(clauses))
                .call()
                .entity(ReadEvaluations.class);
    }

    private String excerptsOf(List<ClauseEntity> clauses, List<String> laws) {
        if (laws.isEmpty()) {
            return NO_EXCERPTS;
        }

        List<Document> excerpts = clauses.stream()
                .flatMap(clause -> provisionIndex.search(queryOf(clause), laws, EXCERPTS_PER_CLAUSE).stream())
                .collect(Collectors.toMap(Document::getId, document -> document, (first, second) -> first, LinkedHashMap::new))
                .values()
                .stream()
                .toList();

        return excerpts.isEmpty() ? NO_EXCERPTS : sourceFormatter.apply(excerpts);
    }

    private String queryOf(ClauseEntity clause) {
        return clause.getTopic().getLabel() + ": " + clause.getDescription();
    }

    private String listOf(List<ClauseEntity> clauses) {
        return IntStream.range(0, clauses.size())
                .mapToObj(index -> (index + 1) + ". [" + clauses.get(index).getTopic().getLabel() + "] " + clauses.get(index).getDescription())
                .collect(Collectors.joining("\n"));
    }

}

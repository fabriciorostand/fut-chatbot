package com.chatbot.licita.evals;

import com.chatbot.licita.rag.CitationParser;
import com.chatbot.licita.rag.LegalReferences;
import org.springframework.core.io.ClassPathResource;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class EvalDataset {

    private static final String QUESTIONS = "evals/datasets/questions/law.json";

    private final JsonMapper jsonMapper = JsonMapper.builder()
            .enable(DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES)
            .build();
    private final CitationParser citationParser = new CitationParser();
    private final LegalReferences legalReferences = new LegalReferences(citationParser);
    private final SourceCatalog sourceCatalog;
    private final ValueUpdates valueUpdates;

    public EvalDataset(KnowledgeBase knowledgeBase) {
        this.sourceCatalog = new SourceCatalog(knowledgeBase.passages(), legalReferences, citationParser);
        this.valueUpdates = new ValueUpdates(knowledgeBase.passagesAndProvisions(), legalReferences, citationParser);
    }

    public ValueUpdates valueUpdates() {
        return valueUpdates;
    }

    public List<EvalCase> cases() throws IOException {
        try (InputStream content = new ClassPathResource(QUESTIONS).getInputStream()) {
            List<Item> items = jsonMapper.readValue(content, new TypeReference<>() {});

            return items.stream()
                    .map(this::caseOf)
                    .toList();
        }
    }

    private EvalCase caseOf(Item item) {
        boolean isVariant = item.variantOf() != null;

        List<EvalTurn> turns = item.turns()
                .stream()
                .map(turn -> turnOf(turn, isVariant))
                .toList();

        return new EvalCase(item.id(), item.variantOf(), item.category(), turns);
    }

    private EvalTurn turnOf(Turn turn, boolean isColloquial) {
        List<ExpectedSource> sources = turn.expectedSources()
                .stream()
                .map(sourceCatalog::resolve)
                .toList();

        boolean isRevoked = sources.stream().anyMatch(sourceCatalog::isRevoked);
        EvalTurn.Flags flags = new EvalTurn.Flags(isRevoked, turn.flags().isAmbiguous(), turn.flags().expectsAbstention(), isColloquial);

        return new EvalTurn(
                turn.question(),
                turn.intent(),
                flags,
                concat(sources, updatingSources(sources)),
                concat(turn.essentialTerms(), currentValues(sources, source -> !source.isList())),
                concat(turn.complementaryTerms(), currentValues(sources, ExpectedSource::isList)),
                turn.forbiddenTerms()
        );
    }

    private List<ExpectedSource> updatingSources(List<ExpectedSource> sources) {
        return sources.stream()
                .filter(source -> !source.isList())
                .flatMap(source -> source.provisions().stream())
                .flatMap(this::updatesOf)
                .map(update -> legalReferences.citation(update.document()))
                .distinct()
                .map(ExpectedSource::of)
                .toList();
    }

    private List<String> currentValues(List<ExpectedSource> sources, Predicate<ExpectedSource> filter) {
        return sources.stream()
                .filter(filter)
                .flatMap(source -> source.provisions().stream())
                .map(this::currentValueOf)
                .filter(value -> !value.isEmpty())
                .distinct()
                .toList();
    }

    private String currentValueOf(String provision) {
        return updatesOf(provision)
                .map(ValueUpdate::updatedTerm)
                .collect(Collectors.joining("|"));
    }

    private Stream<ValueUpdate> updatesOf(String provision) {
        return Arrays.stream(provision.split("\\|"))
                .flatMap(alternative -> valueUpdates.of(alternative).stream());
    }

    private <T> List<T> concat(List<T> first, List<T> second) {
        return Stream.concat(first.stream(), second.stream())
                .toList();
    }

    private record Item(String id, String variantOf, String category, List<Turn> turns) {
    }

    private record Turn(String question, String intent, Flags flags, List<String> expectedSources, List<String> essentialTerms,
                        List<String> complementaryTerms, List<String> forbiddenTerms) {
    }

    private record Flags(boolean isAmbiguous, boolean expectsAbstention) {
    }

}

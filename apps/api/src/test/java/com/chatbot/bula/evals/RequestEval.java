package com.chatbot.bula.evals;

import com.chatbot.bula.FutApplication;
import com.chatbot.bula.domains.message.classification.ClassifiedRequests;
import com.chatbot.bula.domains.message.classification.RequestCategory;
import com.chatbot.bula.domains.message.classification.RequestClassifier;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.io.ClassPathResource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

@Testcontainers
class RequestEval {

    @Container
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(EvalDatabase.PGVECTOR);

    private final JsonMapper jsonMapper = new JsonMapper();
    private final EvalDatabase database = new EvalDatabase(POSTGRES);

    @Test
    void evaluate() throws IOException {
        EvalMatrix matrix = read(System.getProperty("eval.matrix", "evals/smoke.json"), new TypeReference<>() {});
        List<RequestCase> cases = cases();
        List<RequestCase> fileQuestions = fileQuestions();

        for (EvalConfig config : matrix.configs()) {
            String report = runConfig(config, cases, fileQuestions);
            Path file = Path.of("target", "evals", "requests-" + config.fileName() + ".md");

            Files.createDirectories(file.getParent());
            Files.writeString(file, report);
            System.out.println(report);
        }
    }

    private List<RequestCase> cases() throws IOException {
        List<RequestCase> cases = new ArrayList<>(read("evals/datasets/request-classification.json", new TypeReference<>() {}));

        new EvalDataset(new KnowledgeBase()).cases()
                .stream()
                .map(legal -> legal.questions().get(0))
                .map(question -> new RequestCase(question, "", "", List.of(RequestCategory.LEGAL)))
                .forEach(cases::add);

        return cases;
    }

    private List<RequestCase> fileQuestions() throws IOException {
        List<QuestionCase> fileQuestions = read("evals/datasets/file-questions.json", new TypeReference<>() {});

        return fileQuestions.stream()
                .map(fileQuestion -> fileQuestion.turns().get(0).question())
                .map(question -> new RequestCase(question, "", "", List.of(RequestCategory.DOCUMENT_QUESTION)))
                .toList();
    }

    private String runConfig(EvalConfig config, List<RequestCase> cases, List<RequestCase> fileQuestions) {
        try (ConfigurableApplicationContext context = start(config)) {
            RequestClassifier classifier = context.getBean(RequestClassifier.class);

            return "# Classificação de pedidos · " + config.name() + "\n"
                    + measure(classifier, "Conversa sem arquivo", cases, false)
                    + measure(classifier, "Conversa com arquivo", cases, true)
                    + measure(classifier, "Perguntas sobre o edital", fileQuestions, true);
        }
    }

    private String measure(RequestClassifier classifier, String title, List<RequestCase> cases, boolean hasFiles) {
        List<String> misses = new ArrayList<>();
        int exact = 0;
        int rightPath = 0;

        for (RequestCase requestCase : cases) {
            ClassifiedRequests classified = classifier.classify(requestCase.message(), requestCase.previousQuestion(), requestCase.previousAnswer(), hasFiles);

            if (relevant(classified.categories()).equals(relevant(requestCase.expected()))) {
                exact++;
            } else {
                misses.add("- " + requestCase.message() + " → " + classified.categories() + ", esperado " + requestCase.expected());
            }

            if (classified.usesKnowledgeBase() == usesKnowledgeBase(requestCase)) {
                rightPath++;
            }
        }

        return "\n## " + title + "\n\n"
                + "Categorias exatas: " + exact + "/" + cases.size() + "\n"
                + "Caminho certo (base jurídica ou não): " + rightPath + "/" + cases.size() + "\n\n"
                + String.join("\n", misses) + "\n";
    }

    private Set<RequestCategory> relevant(List<RequestCategory> categories) {
        Set<RequestCategory> relevant = EnumSet.noneOf(RequestCategory.class);
        relevant.addAll(categories);
        relevant.remove(RequestCategory.OTHER);

        return relevant;
    }

    private boolean usesKnowledgeBase(RequestCase requestCase) {
        return requestCase.expected().contains(RequestCategory.LEGAL) || requestCase.expected().equals(List.of(RequestCategory.OTHER));
    }

    private ConfigurableApplicationContext start(EvalConfig config) {
        List<String> arguments = new ArrayList<>(config.arguments());
        arguments.addAll(database.connectionArguments());
        arguments.add("--server.port=0");

        return new SpringApplicationBuilder(FutApplication.class)
                .web(WebApplicationType.SERVLET)
                .profiles("eval")
                .run(arguments.toArray(String[]::new));
    }

    private <T> T read(String path, TypeReference<T> type) throws IOException {
        try (InputStream content = new ClassPathResource(path).getInputStream()) {
            return jsonMapper.readValue(content, type);
        }
    }

}

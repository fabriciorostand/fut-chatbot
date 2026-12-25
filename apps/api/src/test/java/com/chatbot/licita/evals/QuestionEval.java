package com.chatbot.licita.evals;

import com.chatbot.licita.LicitaApplication;
import com.chatbot.licita.domains.message.dtos.MessageResponse;
import com.chatbot.licita.domains.uploadedfile.dtos.UploadedFileResponse;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Testcontainers
class QuestionEval {

    private static final List<QuestionDataset> DATASETS = List.of(
            new QuestionDataset("files", "Perguntas sobre o edital", List.of("edital-linhares.pdf")),
            new QuestionDataset("company", "Perguntas sobre a empresa", List.of())
    );

    @Container
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(EvalDatabase.PGVECTOR);

    private final JsonMapper jsonMapper = new JsonMapper();
    private final EvalDatabase database = new EvalDatabase(POSTGRES);

    @Test
    void evaluate() throws Exception {
        EvalMatrix matrix = read(System.getProperty("eval.matrix", "evals/smoke.json"), new TypeReference<>() {});

        for (EvalConfig config : matrix.configs()) {
            runConfig(config);
        }
    }

    private void runConfig(EvalConfig config) throws Exception {
        try (ConfigurableApplicationContext context = start(config)) {
            database.loadVectorStore(context);
            RestClient restClient = restClientOf(context);
            Map<String, UUID> uploaded = new HashMap<>();

            for (QuestionDataset dataset : DATASETS) {
                String report = reportOf(dataset, config, restClient, uploaded);
                Path file = Path.of("target", "evals", "questions-" + dataset.name() + "-" + config.fileName() + ".md");

                Files.createDirectories(file.getParent());
                Files.writeString(file, report);
                System.out.println(report);
            }
        }
    }

    private String reportOf(QuestionDataset dataset, EvalConfig config, RestClient restClient, Map<String, UUID> uploaded)
            throws IOException {
        List<QuestionCase> cases = read("evals/datasets/questions/" + dataset.name() + ".json", new TypeReference<List<QuestionCase>>() {})
                .stream()
                .filter(question -> allowedFiles().map(files -> question.usesOnly(files, dataset.defaultFiles())).orElse(true))
                .toList();
        StringBuilder details = new StringBuilder();
        int approved = 0;

        for (QuestionCase question : cases) {
            List<EvalAnswer> answers = converse(restClient, question, dataset.defaultFiles(), uploaded);

            if (answers.stream().allMatch(EvalAnswer::passed)) {
                approved++;
            }

            answers.forEach(answer -> details.append(describe(question, answer)));
        }

        return "# " + dataset.title() + " · " + config.name() + "\n\n"
                + "Aprovadas: " + approved + "/" + cases.size() + "\n"
                + details;
    }

    private Optional<Set<String>> allowedFiles() {
        return Optional.ofNullable(System.getProperty("eval.files"))
                .map(files -> Set.of(files.split(",")));
    }

    private UUID upload(RestClient restClient, String fileName) {
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file", new ClassPathResource("evals/files/" + fileName));

        return restClient.post()
                .uri("/files")
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(body)
                .retrieve()
                .body(UploadedFileResponse.class)
                .id();
    }

    private List<EvalAnswer> converse(RestClient restClient,
                                      QuestionCase question,
                                      List<String> defaultFiles,
                                      Map<String, UUID> uploaded) {
        List<EvalAnswer> answers = new ArrayList<>();
        String path = "/chats/first-message";

        for (int index = 0; index < question.turns().size(); index++) {
            QuestionCase.Turn turn = question.turns().get(index);
            List<UUID> fileIds = question.filesOf(index, defaultFiles)
                    .stream()
                    .map(fileName -> uploaded.computeIfAbsent(fileName, name -> upload(restClient, name)))
                    .toList();
            Instant start = Instant.now();
            ResponseEntity<byte[]> response = restClient.post()
                    .uri(path)
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.TEXT_EVENT_STREAM)
                    .body(Map.of("message", turn.question(), "fileIds", fileIds))
                    .retrieve()
                    .toEntity(byte[].class);

            answers.add(answerTo(turn, response, Duration.between(start, Instant.now())));

            if (index == 0) {
                path = "/chats/" + response.getHeaders().getFirst("X-Chat-Id") + "/messages";
            }
        }

        return answers;
    }

    private EvalAnswer answerTo(QuestionCase.Turn turn, ResponseEntity<byte[]> response, Duration elapsed) {
        List<MessageResponse> messages = new String(response.getBody(), StandardCharsets.UTF_8).lines()
                .filter(line -> line.startsWith("data:"))
                .map(line -> jsonMapper.readValue(line.substring("data:".length()), MessageResponse.class))
                .toList();
        String answer = messages.stream()
                .map(MessageResponse::content)
                .collect(Collectors.joining());
        List<String> sources = messages.get(messages.size() - 1)
                .sources();

        return new EvalAnswer(turn.toEvalTurn(), sources, turn.missingPages(sources), List.of(), "", answer, elapsed);
    }

    private String describe(QuestionCase question, EvalAnswer answer) {
        return "\n## " + (answer.passed() ? "✔ " : "✘ ") + question.id() + ": " + answer.turn().question()
                + " (" + answer.elapsed().toSeconds() + "s)\n\n"
                + answer.answer().strip() + "\n\n"
                + "Fontes: " + String.join("; ", answer.retrievedSources()) + "\n"
                + (answer.passed() ? "" : "Motivo: " + String.join("; ", answer.rejections()) + "\n");
    }

    private RestClient restClientOf(ConfigurableApplicationContext context) {
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory();
        requestFactory.setReadTimeout(Duration.ofMinutes(5));

        return RestClient.builder()
                .baseUrl("http://localhost:" + context.getEnvironment().getRequiredProperty("local.server.port") + "/api")
                .requestFactory(requestFactory)
                .build();
    }

    private ConfigurableApplicationContext start(EvalConfig config) {
        List<String> arguments = new ArrayList<>(config.arguments());
        arguments.addAll(database.connectionArguments());
        arguments.add("--server.port=0");

        return new SpringApplicationBuilder(LicitaApplication.class)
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

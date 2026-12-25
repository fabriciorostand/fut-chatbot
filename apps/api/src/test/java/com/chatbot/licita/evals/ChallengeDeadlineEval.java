package com.chatbot.licita.evals;

import com.chatbot.licita.LicitaApplication;
import com.chatbot.licita.domains.challenge.ChallengeDeadline;
import com.chatbot.licita.domains.challenge.ChallengeDeadlines;
import com.chatbot.licita.domains.uploadedfile.BiddingFiles;
import com.chatbot.licita.domains.uploadedfile.UploadedFileRepository;
import com.chatbot.licita.domains.uploadedfile.dtos.UploadedFileResponse;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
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
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Testcontainers
class ChallengeDeadlineEval {

    @Container
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(EvalDatabase.PGVECTOR);

    private final JsonMapper jsonMapper = new JsonMapper();
    private final EvalDatabase database = new EvalDatabase(POSTGRES);

    @Test
    void evaluate() throws IOException {
        EvalMatrix matrix = read(System.getProperty("eval.matrix", "evals/smoke.json"), new TypeReference<>() {});
        List<DeadlineCase> cases = read("evals/datasets/bidding/challenge-deadlines.json", new TypeReference<>() {});

        for (EvalConfig config : matrix.configs()) {
            runConfig(config, cases);
        }
    }

    private void runConfig(EvalConfig config, List<DeadlineCase> cases) throws IOException {
        try (ConfigurableApplicationContext context = start(config)) {
            RestClient restClient = restClientOf(context);
            Map<String, BiddingFiles> biddings = new HashMap<>();
            List<String> lines = new ArrayList<>();
            int right = 0;

            for (DeadlineCase deadlineCase : cases) {
                BiddingFiles bidding = biddings.computeIfAbsent(deadlineCase.file(), file -> biddingOf(context, upload(restClient, file)));
                ChallengeDeadline deadline = context.getBean(ChallengeDeadlines.class).of(bidding, deadlineCase.type());
                boolean isRight = deadlineCase.matches(deadline);
                right += isRight ? 1 : 0;
                lines.add("- " + (isRight ? "certo" : "ERRADO") + " · " + deadlineCase.file() + " · " + deadlineCase.type() + ": " + deadline.notice());
            }

            String report = "# Prazos das petições · " + config.name() + "\n\n"
                    + "Certos: " + right + "/" + cases.size() + "\n\n"
                    + String.join("\n", lines) + "\n";
            Path file = Path.of("target", "evals", "challenge-deadlines-" + config.fileName() + ".md");

            Files.createDirectories(file.getParent());
            Files.writeString(file, report);
            System.out.println(report);
        }
    }

    private BiddingFiles biddingOf(ConfigurableApplicationContext context, UUID fileId) {
        UploadedFileRepository uploadedFileRepository = context.getBean(UploadedFileRepository.class);

        return new TransactionTemplate(context.getBean(PlatformTransactionManager.class))
                .execute(status -> BiddingFiles.of(List.of(uploadedFileRepository.findById(fileId).orElseThrow())));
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

package com.chatbot.licita.evals;

import com.chatbot.licita.LicitaApplication;
import com.chatbot.licita.domains.message.dtos.MessageResponse;
import com.chatbot.licita.domains.requirement.RequirementService;
import com.chatbot.licita.domains.uploadedfile.BiddingFiles;
import com.chatbot.licita.domains.uploadedfile.UploadedFileRepository;
import com.chatbot.licita.domains.uploadedfile.dtos.UploadedFileResponse;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.jdbc.core.JdbcTemplate;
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
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Testcontainers
class TeamRoleEval {

    private static final List<String> QUESTIONS = List.of(
            "Monte a equipe que esse pregão pede",
            "Quais certificações e experiência os profissionais precisam ter?"
    );

    private static final String SAVED_TEAM_ROLES = """
            SELECT role, quantity, qualifications, proof_moment, page
            FROM bidding_team_roles
            ORDER BY position
            """;

    @Container
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(EvalDatabase.PGVECTOR);

    private final JsonMapper jsonMapper = new JsonMapper();
    private final EvalDatabase database = new EvalDatabase(POSTGRES);

    @Test
    void evaluate() throws IOException {
        EvalMatrix matrix = read(System.getProperty("eval.matrix", "evals/smoke.json"), new TypeReference<>() {});
        TeamRoleDataset dataset = read("evals/datasets/bidding/team-roles.json", new TypeReference<>() {});

        for (EvalConfig config : matrix.configs()) {
            runConfig(config, dataset);
        }
    }

    private void runConfig(EvalConfig config, TeamRoleDataset dataset) throws IOException {
        try (ConfigurableApplicationContext context = start(config)) {
            RestClient restClient = restClientOf(context);
            UUID fileId = upload(restClient, dataset.file());
            readTeamRoles(context, fileId);
            String answers = converse(restClient, fileId);
            List<SavedTeamRole> saved = context.getBean(JdbcTemplate.class)
                    .query(SAVED_TEAM_ROLES, (row, number) -> new SavedTeamRole(row.getString("role"), row.getString("quantity"),
                            row.getString("qualifications"), row.getString("proof_moment"), row.getInt("page")));
            String report = "# Cargos · " + config.name() + "\n\n" + reportOf(dataset, saved) + answers;
            Path file = Path.of("target", "evals", "team-roles-" + config.fileName() + ".md");

            Files.createDirectories(file.getParent());
            Files.writeString(file, report);
            System.out.println(report);
        }
    }

    private void readTeamRoles(ConfigurableApplicationContext context, UUID fileId) {
        UploadedFileRepository uploadedFileRepository = context.getBean(UploadedFileRepository.class);
        BiddingFiles bidding = new TransactionTemplate(context.getBean(PlatformTransactionManager.class))
                .execute(status -> BiddingFiles.of(List.of(uploadedFileRepository.findById(fileId).orElseThrow())));

        context.getBean(RequirementService.class).teamRolesOf(bidding);
    }

    private String converse(RestClient restClient, UUID fileId) {
        StringBuilder answers = new StringBuilder();

        for (String question : QUESTIONS) {
            Instant start = Instant.now();
            ResponseEntity<byte[]> response = restClient.post()
                    .uri("/chats/first-message")
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.TEXT_EVENT_STREAM)
                    .body(Map.of("message", question, "fileIds", List.of(fileId)))
                    .retrieve()
                    .toEntity(byte[].class);

            answers.append(describe(question, response, Duration.between(start, Instant.now())));
        }

        return answers.toString();
    }

    private String describe(String question, ResponseEntity<byte[]> response, Duration elapsed) {
        List<MessageResponse> messages = new String(response.getBody(), StandardCharsets.UTF_8).lines()
                .filter(line -> line.startsWith("data:"))
                .map(line -> jsonMapper.readValue(line.substring("data:".length()), MessageResponse.class))
                .toList();
        String answer = messages.stream()
                .map(MessageResponse::content)
                .collect(Collectors.joining());
        List<String> sources = messages.get(messages.size() - 1)
                .sources();

        return "\n## " + question + " (" + elapsed.toSeconds() + "s)\n\n"
                + answer.strip() + "\n\n"
                + "Fontes: " + String.join("; ", sources) + "\n";
    }

    private String reportOf(TeamRoleDataset dataset, List<SavedTeamRole> saved) {
        List<String> found = new ArrayList<>();
        List<String> problems = new ArrayList<>();
        List<String> missing = new ArrayList<>();

        for (TeamRoleDataset.ExpectedTeamRole expected : dataset.roles()) {
            List<SavedTeamRole> matches = saved.stream()
                    .filter(expected::describes)
                    .toList();
            List<String> issues = matches.isEmpty() ? List.of() : expected.problemsOf(matches.get(0));

            if (matches.isEmpty()) {
                missing.add(expected.id());
            } else if (issues.isEmpty()) {
                found.add(expected.id());
            } else {
                problems.add(expected.id() + ": " + String.join("; ", issues));
            }
        }

        List<String> invented = dataset.absent()
                .stream()
                .filter(absent -> saved.stream().anyMatch(absent::appearsIn))
                .map(absent -> absent.id() + ": " + absent.description())
                .toList();

        return "Cargos certos: " + found.size() + "/" + dataset.roles().size() + "\n"
                + "Gravados: " + saved.size() + "\n"
                + section("Com problema", problems)
                + section("Faltando", missing)
                + section("Papéis do órgão listados", invented)
                + section("Lista gravada", saved.stream()
                .map(SavedTeamRole::describe)
                .toList());
    }

    private String section(String title, List<String> lines) {
        if (lines.isEmpty()) {
            return "";
        }

        return "\n## " + title + "\n\n- " + String.join("\n- ", lines) + "\n";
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

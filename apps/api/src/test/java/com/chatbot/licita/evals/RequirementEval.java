package com.chatbot.licita.evals;

import com.chatbot.licita.LicitaApplication;
import com.chatbot.licita.domains.compliance.Compliance;
import com.chatbot.licita.domains.compliance.ComplianceService;
import com.chatbot.licita.domains.compliance.RequirementComparison;
import com.chatbot.licita.domains.message.dtos.MessageResponse;
import com.chatbot.licita.domains.uploadedfile.BiddingFiles;
import com.chatbot.licita.domains.uploadedfile.UploadedFileRepository;
import com.chatbot.licita.domains.uploadedfile.dtos.UploadedFileResponse;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.support.GenericApplicationContext;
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
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Testcontainers
class RequirementEval {

    private static final List<String> QUESTIONS = List.of(
            "Quais são os requisitos de habilitação e as condições de participação deste certame?",
            "Nossa empresa atende aos requisitos deste certame?",
            "Quais são os requisitos de qualificação técnica?"
    );

    private static final String SAVED_REQUIREMENTS = """
            SELECT r.category, r.description, r.page, f.type
            FROM bidding_requirements r
            JOIN uploaded_files f ON f.id = r.uploaded_file_id
            ORDER BY r.position
            """;

    private static final ZoneId SAO_PAULO = ZoneId.of("America/Sao_Paulo");
    private static final Clock CONFERENCE_DAY = Clock.fixed(LocalDate.of(2026, 12, 21).atTime(12, 0).atZone(SAO_PAULO).toInstant(), SAO_PAULO);

    @Container
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(EvalDatabase.PGVECTOR);

    private final JsonMapper jsonMapper = new JsonMapper();
    private final EvalDatabase database = new EvalDatabase(POSTGRES);

    @Test
    void evaluate() throws IOException {
        EvalMatrix matrix = read(System.getProperty("eval.matrix", "evals/smoke.json"), new TypeReference<>() {});
        RequirementDataset dataset = read("evals/datasets/bidding/requirements.json", new TypeReference<>() {});
        List<ExpectedCompliance> compliance = read("evals/datasets/bidding/compliance.json", new TypeReference<>() {});

        for (EvalConfig config : matrix.configs()) {
            runConfig(config, dataset, compliance);
        }
    }

    private void runConfig(EvalConfig config, RequirementDataset dataset, List<ExpectedCompliance> expectedCompliance) throws IOException {
        try (ConfigurableApplicationContext context = start(config)) {
            RestClient restClient = restClientOf(context);
            JdbcTemplate jdbcTemplate = context.getBean(JdbcTemplate.class);
            jdbcTemplate.update("DELETE FROM bidding_requirements");
            jdbcTemplate.update("UPDATE uploaded_files SET requirements_read_at = NULL");
            UUID fileId = upload(restClient, dataset.file());

            String answers = converse(restClient, fileId);
            List<SavedRequirement> saved = jdbcTemplate.query(SAVED_REQUIREMENTS, (row, number) -> new SavedRequirement(
                    row.getString("category"), row.getString("description"), row.getInt("page"), row.getString("type")));
            Compliance compliance = complianceOf(context, fileId);
            String report = "# Requisitos · " + config.name() + "\n\n" + reportOf(dataset, saved)
                    + complianceReportOf(expectedCompliance, compliance) + answers;
            Path file = Path.of("target", "evals", "requirements-" + config.fileName() + ".md");

            Files.createDirectories(file.getParent());
            Files.writeString(file, report);
            System.out.println(report);
        }
    }

    private String reportOf(RequirementDataset dataset, List<SavedRequirement> saved) {
        List<ExpectedRequirement> found = new ArrayList<>();
        List<String> wrongPages = new ArrayList<>();
        List<String> missing = new ArrayList<>();

        for (ExpectedRequirement expected : dataset.requirements()) {
            List<SavedRequirement> matches = saved.stream()
                    .filter(expected::describes)
                    .toList();

            if (matches.isEmpty()) {
                missing.add(expected.id() + ": " + expected.description());
            } else if (matches.stream().noneMatch(expected::citesTheRightPage)) {
                wrongPages.add(expected.id() + ": p. " + matches.get(0).page() + ", esperado " + expected.pages());
            } else {
                found.add(expected);
            }
        }

        List<String> invented = dataset.absent()
                .stream()
                .filter(absent -> saved.stream().anyMatch(absent::appearsIn))
                .map(absent -> absent.id() + ": " + absent.description())
                .toList();
        List<String> extras = saved.stream()
                .filter(requirement -> dataset.requirements().stream().noneMatch(expected -> expected.describes(requirement)))
                .map(requirement -> requirement.category() + " · " + requirement.description() + " (p. " + requirement.page() + ")")
                .toList();

        return "Encontrados com a página certa: " + found.size() + "/" + dataset.requirements().size() + "\n"
                + "Gravados: " + saved.size() + "\n"
                + section("Página errada", wrongPages)
                + section("Faltando", missing)
                + section("Inventados", invented)
                + section("Fora do gabarito (conferir)", extras)
                + section("Lista gravada", saved.stream()
                .map(requirement -> requirement.category() + " · " + requirement.description() + " (p. " + requirement.page() + ")")
                .toList());
    }

    private Compliance complianceOf(ConfigurableApplicationContext context, UUID fileId) {
        UploadedFileRepository uploadedFileRepository = context.getBean(UploadedFileRepository.class);
        BiddingFiles bidding = new TransactionTemplate(context.getBean(PlatformTransactionManager.class))
                .execute(status -> BiddingFiles.of(List.of(uploadedFileRepository.findById(fileId).orElseThrow())));

        return context.getBean(ComplianceService.class).complianceOf(bidding);
    }

    private String complianceReportOf(List<ExpectedCompliance> expected, Compliance compliance) {
        List<String> right = new ArrayList<>();
        List<String> wrong = new ArrayList<>();
        List<String> outside = new ArrayList<>();

        for (RequirementComparison comparison : compliance.comparisons()) {
            String line = comparison.situation() + " · " + comparison.requirement().getDescription() + " · " + comparison.reason();
            expected.stream()
                    .filter(rule -> rule.describes(comparison))
                    .findFirst()
                    .ifPresentOrElse(
                            rule -> (rule.accepts(comparison) ? right : wrong).add(rule.id() + ": " + line
                                    + (rule.accepts(comparison) ? "" : " (esperado " + rule.situations() + ")")),
                            () -> outside.add(line));
        }

        return "\n# Conferência com o perfil\n\n"
                + compliance.referenceDate().note() + "\n\n"
                + "Situação certa: " + right.size() + "/" + (right.size() + wrong.size()) + "\n"
                + section("Situação errada", wrong)
                + section("Fora do gabarito (conferir)", outside)
                + section("Situação certa", right);
    }

    private String section(String title, List<String> lines) {
        String items = lines.stream()
                .map(line -> "- " + line)
                .collect(Collectors.joining("\n"));

        return "\n## " + title + " (" + lines.size() + ")\n\n" + items + "\n";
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
                .initializers(context -> ((GenericApplicationContext) context)
                        .registerBean("conferenceDayClock", Clock.class, () -> CONFERENCE_DAY, bean -> bean.setPrimary(true)))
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

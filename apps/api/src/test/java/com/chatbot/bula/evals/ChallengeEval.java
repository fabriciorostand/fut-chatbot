package com.chatbot.bula.evals;

import com.chatbot.bula.FutApplication;
import com.chatbot.bula.domains.challenge.ChallengeInterpreter;
import com.chatbot.bula.domains.challenge.UnderstoodChallenge;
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
import java.util.List;

@Testcontainers
class ChallengeEval {

    @Container
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(EvalDatabase.PGVECTOR);

    private final JsonMapper jsonMapper = new JsonMapper();
    private final EvalDatabase database = new EvalDatabase(POSTGRES);

    @Test
    void evaluate() throws IOException {
        EvalMatrix matrix = read(System.getProperty("eval.matrix", "evals/smoke.json"), new TypeReference<>() {});
        List<ChallengeCase> cases = read("evals/datasets/challenges.json", new TypeReference<>() {});

        for (EvalConfig config : matrix.configs()) {
            String report = runConfig(config, cases);
            Path file = Path.of("target", "evals", "challenges-" + config.fileName() + ".md");

            Files.createDirectories(file.getParent());
            Files.writeString(file, report);
            System.out.println(report);
        }
    }

    private String runConfig(EvalConfig config, List<ChallengeCase> cases) {
        try (ConfigurableApplicationContext context = start(config)) {
            ChallengeInterpreter interpreter = context.getBean(ChallengeInterpreter.class);
            List<String> misses = new ArrayList<>();
            int rightTypes = 0;
            int rightPoints = 0;

            for (ChallengeCase challengeCase : cases) {
                UnderstoodChallenge understood = interpreter.understand(challengeCase.message(), challengeCase.conversation());
                boolean rightType = challengeCase.hasTheRightType(understood);
                boolean rightPoint = challengeCase.hasTheRightPoint(understood);
                rightTypes += rightType ? 1 : 0;
                rightPoints += rightPoint ? 1 : 0;

                if (!rightType || !rightPoint) {
                    misses.add("- " + challengeCase.message() + " → " + understood.type() + ", ponto " + understood.point()
                            + "; esperado " + challengeCase.type() + ", ponto " + challengeCase.pointKeywords());
                }
            }

            return "# Pedidos de petição · " + config.name() + "\n\n"
                    + "Tipo certo: " + rightTypes + "/" + cases.size() + "\n"
                    + "Ponto certo: " + rightPoints + "/" + cases.size() + "\n\n"
                    + String.join("\n", misses) + "\n";
        }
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

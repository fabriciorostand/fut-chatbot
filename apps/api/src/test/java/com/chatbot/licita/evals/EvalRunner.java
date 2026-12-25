package com.chatbot.licita.evals;

import com.chatbot.licita.domains.message.dtos.MessageResponse;
import com.chatbot.licita.rag.CitationParser;
import com.chatbot.licita.rag.LegalReferences;
import io.micrometer.observation.ObservationRegistry;
import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.api.baggage.Baggage;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanContext;
import io.opentelemetry.api.trace.TraceFlags;
import io.opentelemetry.api.trace.TraceState;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.context.Context;
import io.opentelemetry.context.Scope;
import io.opentelemetry.context.propagation.TextMapPropagator;
import io.opentelemetry.context.propagation.TextMapSetter;
import org.springframework.ai.document.Document;
import org.springframework.context.ApplicationContext;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

public class EvalRunner {

    private static final SpanContext UNSAMPLED = SpanContext.create(
            "0af7651916cd43dd8448eb211c80319c", "b7ad6b7169203331", TraceFlags.getDefault(), TraceState.getDefault());
    private static final TextMapSetter<HttpHeaders> HEADERS = (headers, key, value) -> headers.set(key, value);
    private static final Duration ANSWER_TIMEOUT = Duration.ofMinutes(5);

    private final RestClient restClient;
    private final TextMapPropagator propagator;
    private final Tracer tracer;
    private final Langfuse langfuse;
    private final ChatRequests chatRequests = new ChatRequests();
    private final ExpectedSources expectedSources;
    private final ValueUpdates valueUpdates;
    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    public EvalRunner(ApplicationContext context, Langfuse langfuse, ValueUpdates valueUpdates) {
        OpenTelemetry openTelemetry = context.getBean(OpenTelemetry.class);
        int port = context.getEnvironment().getRequiredProperty("local.server.port", Integer.class);
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory();
        requestFactory.setReadTimeout(ANSWER_TIMEOUT);

        this.restClient = RestClient.builder()
                .baseUrl("http://localhost:" + port + "/api/chats")
                .requestFactory(requestFactory)
                .build();
        this.propagator = openTelemetry.getPropagators().getTextMapPropagator();
        this.tracer = openTelemetry.getTracer("evals");
        this.langfuse = langfuse;
        this.valueUpdates = valueUpdates;
        this.expectedSources = new ExpectedSources(context.getBean(LegalReferences.class), context.getBean(CitationParser.class));

        context.getBean(ObservationRegistry.class)
                .observationConfig()
                .observationHandler(chatRequests);
    }

    public void warmUp(EvalCase evalCase) {
        try (Scope scope = Context.root().with(Span.wrap(UNSAMPLED)).makeCurrent()) {
            converse(evalCase, 0);
        }
    }

    public EvalResult run(EvalCase evalCase, EvalExperiment experiment) {
        Span span = tracer.spanBuilder("responder-pergunta")
                .setNoParent()
                .startSpan();

        Baggage baggage = experiment.baggageOf(evalCase, span.getSpanContext().getSpanId());
        baggage.forEach((key, entry) -> span.setAttribute(key, entry.getValue()));

        try (Scope scope = Context.current().with(span).with(baggage).makeCurrent()) {
            EvalResult result = converse(evalCase, experiment.repetition());

            describe(span, result, experiment);
            langfuse.score(span.getSpanContext(), result);

            return result;
        } finally {
            span.end();
        }
    }

    private EvalResult converse(EvalCase evalCase, int repetition) {
        List<EvalAnswer> answers = new ArrayList<>();
        String path = "/first-message";
        UUID chatId = null;

        for (EvalTurn turn : evalCase.turns()) {
            Instant start = Instant.now();
            ResponseEntity<byte[]> response = send(path, turn.question());
            Duration elapsed = Duration.between(start, Instant.now());

            if (chatId == null) {
                chatId = UUID.fromString(response.getHeaders().getFirst("X-Chat-Id"));
                path = "/" + chatId + "/messages";
            }

            answers.add(answerTo(turn, chatId, response, elapsed));
        }

        return new EvalResult(evalCase, repetition, answers);
    }

    private ResponseEntity<byte[]> send(String path, String question) {
        return restClient.post()
                .uri(path)
                .headers(headers -> propagator.inject(Context.current(), headers, HEADERS))
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.TEXT_EVENT_STREAM)
                .body(Map.of("message", question))
                .retrieve()
                .toEntity(byte[].class);
    }

    private EvalAnswer answerTo(EvalTurn turn, UUID chatId, ResponseEntity<byte[]> response, Duration elapsed) {
        List<MessageResponse> messages = messagesOf(new String(response.getBody(), StandardCharsets.UTF_8));

        String answer = messages.stream()
                .map(MessageResponse::content)
                .collect(Collectors.joining());

        List<String> sources = messages.get(messages.size() - 1)
                .sources();

        List<Document> passages = chatRequests.passagesOf(chatId);
        List<String> missingSources = expectedSources.missingIn(passages, turn.expectedProvisions());

        List<OutdatedValue> outdatedValues = valueUpdates.outdatedIn(answer, passages);

        String context = passages.stream()
                .map(Document::getText)
                .collect(Collectors.joining("\n"));

        return new EvalAnswer(turn, sources, missingSources, outdatedValues, context, answer, elapsed);
    }

    private List<MessageResponse> messagesOf(String stream) {
        return stream.lines()
                .filter(line -> line.startsWith("data:"))
                .map(line -> jsonMapper.readValue(line.substring("data:".length()), MessageResponse.class))
                .toList();
    }

    private void describe(Span span, EvalResult result, EvalExperiment experiment) {
        EvalCase evalCase = result.evalCase();
        List<String> answers = result.answers()
                .stream()
                .map(EvalAnswer::answer)
                .toList();
        List<List<String>> retrievedSources = result.answers()
                .stream()
                .map(EvalAnswer::retrievedSources)
                .toList();

        span.setAttribute("langfuse.observation.input", jsonMapper.writeValueAsString(evalCase.questions()));
        span.setAttribute("langfuse.observation.output", jsonMapper.writeValueAsString(answers));
        span.setAttribute("langfuse.observation.metadata.retrievedSources", jsonMapper.writeValueAsString(retrievedSources));
        span.setAttribute("langfuse.experiment.description", experiment.description());
        span.setAttribute("langfuse.experiment.item.expected_output", jsonMapper.writeValueAsString(evalCase.expectedOutput()));
        evalCase.metadata()
                .forEach((key, value) -> span.setAttribute("langfuse.experiment.item.metadata." + key, String.valueOf(value)));
    }

}

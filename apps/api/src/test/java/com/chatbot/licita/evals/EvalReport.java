package com.chatbot.licita.evals;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static com.chatbot.licita.evals.EvalSummary.percent;

public class EvalReport {

    private final EvalConfig config;
    private final EvalSummary summary;
    private final Duration duration;

    public EvalReport(EvalConfig config, List<EvalResult> results, Duration duration) {
        this.config = config;
        this.summary = new EvalSummary(results);
        this.duration = duration;
    }

    public EvalConfig config() {
        return config;
    }

    public Duration duration() {
        return duration;
    }

    public EvalSummary summary() {
        return summary;
    }

    public String headline() {
        return "Aprovação: " + percent(summary.passRate())
                + " (" + summary.passedConversations() + "/" + summary.conversations() + " conversas)"
                + " | Sempre aprovadas: " + summary.consistentCases() + "/" + summary.caseIds().size()
                + " | Fontes: " + percent(summary.sourceRecall())
                + " | Termos: " + percent(summary.termCoverage())
                + " | Tempo médio: " + seconds(summary.averageSeconds())
                + " | Duração: " + duration.toSeconds() + "s";
    }

    public Path write(Path directory) throws IOException {
        Path file = directory.resolve(config.fileName() + ".md");

        Files.createDirectories(directory);
        Files.writeString(file, render(), StandardCharsets.UTF_8);

        return file;
    }

    private String render() {
        StringBuilder report = new StringBuilder();

        report.append("# ").append(config.name()).append("\n\n");
        report.append(properties());
        report.append("- ").append(headline()).append("\n\n");
        report.append(byCategory());
        report.append(byIntent());
        report.append(byFlag());
        report.append(failures());
        report.append(byVariant());
        report.append(byTurn());
        report.append(byCase());

        for (String id : summary.caseIds()) {
            report.append(details(summary.ofCase(id)));
        }

        return report.toString();
    }

    private String properties() {
        StringBuilder section = new StringBuilder("- Fornecedor: `" + config.provider() + "`\n- Modelo: `" + config.model() + "`\n");

        config.calls()
                .forEach((phase, choice) -> section.append("- Fase `").append(phase).append("`: `")
                        .append(choice.provider()).append("` · `").append(choice.model()).append("`\n"));

        config.properties()
                .forEach((property, value) -> section.append("- `").append(property).append("=").append(value).append("`\n"));

        return section.toString();
    }

    private String byCategory() {
        Map<String, EvalSummary> categories = new LinkedHashMap<>();

        summary.categories()
                .forEach(category -> categories.put(category, summary.matching(evalCase -> evalCase.category().equals(category))));

        return table("Categoria", categories);
    }

    private String byIntent() {
        Map<String, EvalSummary> intents = new LinkedHashMap<>();

        summary.intents()
                .forEach(intent -> intents.put(intent, summary.matchingTurns(turn -> turn.intent().equals(intent))));

        return table("Intenção", intents);
    }

    private String byFlag() {
        Map<String, EvalSummary> flags = new LinkedHashMap<>();

        flags.put("revogada", summary.matchingTurns(turn -> turn.flags().isRevoked()));
        flags.put("ambígua", summary.matchingTurns(turn -> turn.flags().isAmbiguous()));
        flags.put("várias fontes", summary.matchingTurns(EvalTurn::multiSource));
        flags.put("abstenção", summary.matchingTurns(turn -> turn.flags().expectsAbstention()));
        flags.put("coloquial", summary.matchingTurns(turn -> turn.flags().isColloquial()));
        flags.put("multi-turno", summary.matching(EvalCase::isMultiTurn));

        return table("Flag", flags) + unexpectedRefusals();
    }

    private String byVariant() {
        List<EvalCase> variants = summary.cases()
                .stream()
                .filter(EvalCase::isVariant)
                .toList();

        if (variants.isEmpty()) {
            return "";
        }

        StringBuilder section = new StringBuilder("## Variações\n\n| Variação | Original | Aprovadas | Aprovadas na original | Fontes | Fontes na original |\n|---|---|---|---|---|---|\n");

        for (EvalCase variant : variants) {
            EvalSummary ofVariant = summary.ofCase(variant.id());
            EvalSummary ofOriginal = summary.ofCase(variant.variantOf());

            section.append("| ").append(variant.id())
                    .append(" | ").append(variant.variantOf())
                    .append(" | ").append(ofVariant.passedConversations()).append("/").append(ofVariant.conversations())
                    .append(" | ").append(ofOriginal.passedConversations()).append("/").append(ofOriginal.conversations())
                    .append(" | ").append(percent(ofVariant.sourceRecall()))
                    .append(" | ").append(percent(ofOriginal.sourceRecall()))
                    .append(" |\n");
        }

        return section.append("\n").toString();
    }

    private String byTurn() {
        List<EvalCase> conversations = summary.cases()
                .stream()
                .filter(EvalCase::isMultiTurn)
                .toList();

        if (conversations.isEmpty()) {
            return "";
        }

        StringBuilder section = new StringBuilder("## Conversas\n\n| Id | Turno | Pergunta | Aprovadas | Fontes | Termos | Tempo médio |\n|---|---|---|---|---|---|---|\n");

        conversations.forEach(conversation -> section.append(turnsOf(conversation)));

        return section.append("\n").toString();
    }

    private String turnsOf(EvalCase conversation) {
        StringBuilder rows = new StringBuilder();

        for (EvalTurn turn : conversation.turns()) {
            EvalSummary ofTurn = summary.ofCase(conversation.id()).matchingTurns(turn::equals);

            rows.append("| ").append(conversation.id())
                    .append(" | ").append(conversation.turns().indexOf(turn) + 1)
                    .append(" | ").append(turn.question())
                    .append(" | ").append(ofTurn.passedConversations()).append("/").append(ofTurn.conversations())
                    .append(" | ").append(percent(ofTurn.sourceRecall()))
                    .append(" | ").append(percent(ofTurn.termCoverage()))
                    .append(" | ").append(seconds(ofTurn.averageSeconds()))
                    .append(" |\n");
        }

        return rows.toString();
    }

    private String failures() {
        if (summary.passedConversations() == summary.conversations()) {
            return "";
        }

        StringBuilder section = new StringBuilder("## Reprovações\n\n"
                + "Falhas de busca: " + summary.failuresBy(FailureCause.RETRIEVAL)
                + " | Falhas de geração: " + summary.failuresBy(FailureCause.GENERATION) + "\n\n"
                + "| Id | Rodada | Pergunta | Causa | Motivo |\n|---|---|---|---|---|\n");

        for (EvalResult result : summary.results()) {
            result.answers()
                    .stream()
                    .filter(answer -> !answer.passed())
                    .forEach(answer -> section.append(failure(result, answer)));
        }

        return section.append("\n").toString();
    }

    private String failure(EvalResult result, EvalAnswer answer) {
        String reasons = String.join("; ", answer.rejections())
                .replace("|", " ou ");

        return "| " + result.evalCase().id()
                + " | " + result.repetition()
                + " | " + answer.turn().question()
                + " | " + answer.failureCause().getLabel()
                + " | " + reasons
                + " |\n";
    }

    private String unexpectedRefusals() {
        EvalSummary answerable = summary.matchingTurns(turn -> !turn.flags().expectsAbstention());

        return "Recusas indevidas: " + answerable.unexpectedRefusals() + " de " + answerable.answers().size()
                + " respostas a perguntas que têm resposta na base\n\n";
    }

    private String table(String title, Map<String, EvalSummary> groups) {
        StringBuilder section = new StringBuilder("## Por " + title.toLowerCase(Locale.ROOT) + "\n\n| " + title + " | Perguntas | Aprovação | Fontes | Termos |\n|---|---|---|---|---|\n");

        groups.forEach((group, ofGroup) -> section.append("| ").append(group)
                .append(" | ").append(ofGroup.caseIds().size())
                .append(" | ").append(percent(ofGroup.passRate()))
                .append(" | ").append(percent(ofGroup.sourceRecall()))
                .append(" | ").append(percent(ofGroup.termCoverage()))
                .append(" |\n"));

        return section.append("\n").toString();
    }

    private String byCase() {
        StringBuilder section = new StringBuilder("## Perguntas\n\n| Id | Categoria | Turnos | Aprovadas | Fontes | Termos | Tempo médio |\n|---|---|---|---|---|---|---|\n");

        for (EvalCase evalCase : summary.cases()) {
            EvalSummary ofCase = summary.ofCase(evalCase.id());

            section.append("| ").append(evalCase.id())
                    .append(" | ").append(evalCase.category())
                    .append(" | ").append(evalCase.turns().size())
                    .append(" | ").append(ofCase.passedConversations()).append("/").append(ofCase.conversations())
                    .append(" | ").append(percent(ofCase.sourceRecall()))
                    .append(" | ").append(percent(ofCase.termCoverage()))
                    .append(" | ").append(seconds(ofCase.averageSeconds()))
                    .append(" |\n");
        }

        return section.append("\n").toString();
    }

    private String details(EvalSummary ofCase) {
        EvalCase evalCase = ofCase.results().get(0).evalCase();
        StringBuilder section = new StringBuilder("## " + evalCase.id() + "\n\n");

        for (EvalResult result : ofCase.results()) {
            section.append(repetition(result));
        }

        return section.toString();
    }

    private String repetition(EvalResult result) {
        StringBuilder section = new StringBuilder("### Rodada " + result.repetition() + " — " + verdict(result.passed()) + "\n\n");

        for (int index = 0; index < result.answers().size(); index++) {
            section.append(turn(index + 1, result.answers().get(index)));
        }

        return section.toString();
    }

    private String turn(int position, EvalAnswer answer) {
        return "#### Turno " + position + " — " + verdict(answer) + "\n\n"
                + "**Pergunta:** " + answer.turn().question() + "\n\n"
                + "**Fontes faltando:** " + listOrDash(answer.missingSources()) + "\n\n"
                + "**Termos essenciais faltando:** " + listOrDash(answer.missingEssentialTerms()) + "\n\n"
                + "**Termos complementares faltando:** " + listOrDash(answer.missingComplementaryTerms()) + "\n\n"
                + "**Termos proibidos encontrados:** " + listOrDash(answer.forbiddenFound()) + "\n\n"
                + "**Trechos recuperados:** " + listOrDash(answer.retrievedSources()) + "\n\n"
                + "**Resposta:**\n\n" + quote(answer.answer()) + "\n\n";
    }

    private String verdict(EvalAnswer answer) {
        if (answer.passed()) {
            return "aprovada";
        }

        return "**reprovada** (falha de " + answer.failureCause().getLabel() + ")";
    }

    private String verdict(boolean passed) {
        return passed ? "aprovada" : "**reprovada**";
    }

    private String listOrDash(List<String> items) {
        if (items.isEmpty()) {
            return "—";
        }

        return String.join(", ", items);
    }

    private String quote(String text) {
        return "> " + text.replace("\n", "\n> ");
    }

    private String seconds(double value) {
        return String.format(Locale.ROOT, "%.1fs", value);
    }

}

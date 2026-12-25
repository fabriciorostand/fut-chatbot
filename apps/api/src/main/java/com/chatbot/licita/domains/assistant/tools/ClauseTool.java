package com.chatbot.licita.domains.assistant.tools;

import com.chatbot.licita.domains.chat.ChatRequestContext;
import com.chatbot.licita.domains.clause.ClauseEntity;
import com.chatbot.licita.domains.clause.ClauseService;
import com.chatbot.licita.domains.clause.ClauseTopic;
import com.chatbot.licita.domains.clause.RiskLevel;
import com.chatbot.licita.domains.uploadedfile.BiddingFiles;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class ClauseTool implements AssistantTool {

    private static final String NO_CLAUSES = "Nenhuma cláusula de custo ou risco foi encontrada nos arquivos enviados.";
    private static final String NONE = "nenhuma";

    private final ClauseService clauseService;

    @Tool(description = "Lista as cláusulas de custo e risco de um certame, como multas, garantia, prazos, pagamento e reajuste, já avaliadas: "
            + "com indício de ilegalidade e o fundamento, pesadas e normais. Diz também quais temas os arquivos não tratam.")
    public String listClauses(@ToolParam(description = BIDDING_NUMBER) int bidding, ToolContext toolContext) {
        ChatRequestContext chatRequest = ChatRequestContext.of(toolContext);
        chatRequest.showProgress("Avaliando as cláusulas e os riscos");

        return chatRequest.chooseBidding(bidding)
                .map(chosen -> clausesOf(chosen, chatRequest))
                .orElse(UNKNOWN_BIDDING);
    }

    private String clausesOf(BiddingFiles bidding, ChatRequestContext chatRequest) {
        List<ClauseEntity> clauses = clauseService.clausesOf(bidding);

        if (clauses.isEmpty()) {
            return NO_CLAUSES;
        }

        clauses.stream()
                .map(ClauseEntity::document)
                .forEach(chatRequest.getFilePages()::add);

        return """
                ## Com indício de ilegalidade
                %s

                ## Pesadas
                %s

                ## Normais
                %s

                ## Temas não tratados nos arquivos
                %s"""
                .formatted(listOf(clauses, RiskLevel.ILLEGAL_SIGN), listOf(clauses, RiskLevel.HEAVY),
                        listOf(clauses, RiskLevel.NORMAL), absentTopicsOf(clauses));
    }

    private String listOf(List<ClauseEntity> clauses, RiskLevel riskLevel) {
        String listed = clauses.stream()
                .filter(clause -> clause.getRiskLevel() == riskLevel)
                .map(ClauseEntity::describe)
                .collect(Collectors.joining("\n"));

        return listed.isEmpty() ? NONE : listed;
    }

    private String absentTopicsOf(List<ClauseEntity> clauses) {
        List<ClauseTopic> present = clauses.stream()
                .map(ClauseEntity::getTopic)
                .toList();
        String absent = Arrays.stream(ClauseTopic.values())
                .filter(topic -> !present.contains(topic))
                .map(ClauseTopic::getLabel)
                .collect(Collectors.joining(", "));

        return absent.isEmpty() ? NONE : absent;
    }

}

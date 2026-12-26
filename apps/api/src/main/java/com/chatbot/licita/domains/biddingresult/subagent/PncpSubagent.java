package com.chatbot.licita.domains.biddingresult.subagent;

import com.chatbot.licita.domains.chat.ChatRequestContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.model.tool.ToolExecutionResult;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class PncpSubagent {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final String MEMORY_PREFIX = "pncp-";
    private static final String NOTHING_DELIVERED = "O certame ainda não foi entregue: a consulta terminou sem resposta. "
            + "Refaça o pedido com o órgão, a cidade, o estado, a modalidade, o número e o ano, ou com o número do PNCP.";
    private static final String FAILED = "A consulta não foi concluída por uma falha do nosso lado, e não do PNCP. Não sabemos se o resultado já saiu. "
            + "Avise o usuário e diga que dá para tentar de novo daqui a alguns minutos.";

    private final ChatClient pncpSubagentChatClient;
    private final Clock clock;

    public String consult(ChatRequestContext chatRequest, String request) {
        try {
            return deliveredIn(answersTo(chatRequest, request));
        } catch (RuntimeException exception) {
            log.error("PNCP subagent failed", exception);

            return FAILED;
        }
    }

    private List<Generation> answersTo(ChatRequestContext chatRequest, String request) {
        return pncpSubagentChatClient.prompt()
                .system(system -> system.param("today", LocalDate.now(clock).format(DATE)))
                .user(request)
                .advisors(advisors -> advisors.param(ChatMemory.CONVERSATION_ID, MEMORY_PREFIX + chatRequest.getChatId()))
                .toolContext(chatRequest.toToolContext())
                .call()
                .chatResponse()
                .getResults();
    }

    private String deliveredIn(List<Generation> answers) {
        String delivered = answers.stream()
                .filter(this::isDelivered)
                .map(answer -> answer.getOutput().getText())
                .collect(Collectors.joining("\n\n"));

        return delivered.isEmpty() ? NOTHING_DELIVERED : delivered;
    }

    private boolean isDelivered(Generation answer) {
        return ToolExecutionResult.FINISH_REASON.equals(answer.getMetadata().getFinishReason());
    }

}

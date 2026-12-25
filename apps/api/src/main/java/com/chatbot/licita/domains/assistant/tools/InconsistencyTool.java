package com.chatbot.licita.domains.assistant.tools;

import com.chatbot.licita.domains.chat.ChatRequestContext;
import com.chatbot.licita.domains.inconsistency.InconsistencyEntity;
import com.chatbot.licita.domains.inconsistency.InconsistencyService;
import com.chatbot.licita.domains.uploadedfile.BiddingFiles;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class InconsistencyTool implements AssistantTool {

    private static final String NO_INCONSISTENCIES = "Nenhuma inconsistência que afete a proposta foi encontrada nos arquivos enviados.";

    private final InconsistencyService inconsistencyService;

    @Tool(description = "Lista os erros e as contradições dentro do edital ou entre o edital e o termo de referência (TR) de um certame, "
            + "com os trechos e o efeito de cada um na proposta.")
    public String listInconsistencies(@ToolParam(description = BIDDING_NUMBER) int bidding, ToolContext toolContext) {
        ChatRequestContext chatRequest = ChatRequestContext.of(toolContext);
        chatRequest.showProgress("Procurando contradições nos documentos");

        return chatRequest.chooseBidding(bidding)
                .map(chosen -> inconsistenciesOf(chosen, chatRequest))
                .orElse(UNKNOWN_BIDDING);
    }

    private String inconsistenciesOf(BiddingFiles bidding, ChatRequestContext chatRequest) {
        List<InconsistencyEntity> inconsistencies = inconsistencyService.inconsistenciesOf(bidding);
        inconsistencies.stream()
                .flatMap(inconsistency -> inconsistency.documents().stream())
                .forEach(chatRequest.getFilePages()::add);

        return inconsistencies.isEmpty() ? NO_INCONSISTENCIES : describe(inconsistencies);
    }

    private String describe(List<InconsistencyEntity> inconsistencies) {
        return inconsistencies.stream()
                .map(InconsistencyEntity::describe)
                .collect(Collectors.joining("\n\n"));
    }

}

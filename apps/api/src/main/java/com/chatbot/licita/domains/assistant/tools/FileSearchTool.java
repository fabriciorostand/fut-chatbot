package com.chatbot.licita.domains.assistant.tools;

import com.chatbot.licita.domains.chat.ChatRequestContext;
import com.chatbot.licita.domains.uploadedfile.BiddingFiles;
import com.chatbot.licita.domains.uploadedfile.chunk.ChunkFormatter;
import com.chatbot.licita.domains.uploadedfile.chunk.FileChunkIndex;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.document.Document;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class FileSearchTool implements AssistantTool {

    private static final int EXCERPTS = 12;

    private final FileChunkIndex fileChunkIndex;
    private final ChunkFormatter chunkFormatter;

    @Tool(description = "Busca no edital e no termo de referência (TR) de um certame os trechos mais próximos de um assunto, com a página de cada um. "
            + "Serve para perguntas pontuais, como prazo, valor, vigência, visita técnica ou forma de pagamento. Faça uma busca para cada assunto.")
    public String searchFiles(@ToolParam(description = BIDDING_NUMBER) int bidding,
                              @ToolParam(description = "Assunto procurado, com as palavras que o edital usaria, como prazo de vigência do contrato") String subject,
                              ToolContext toolContext) {
        ChatRequestContext chatRequest = ChatRequestContext.of(toolContext);
        chatRequest.showProgress("Consultando o edital");

        return chatRequest.chooseBidding(bidding)
                .map(chosen -> search(chosen, subject, chatRequest))
                .orElse(UNKNOWN_BIDDING);
    }

    private String search(BiddingFiles bidding, String subject, ChatRequestContext chatRequest) {
        List<Document> excerpts = fileChunkIndex.search(subject, bidding.fileIds(), EXCERPTS);
        chatRequest.getFilePages().addAll(excerpts);

        return chunkFormatter.apply(excerpts);
    }

}

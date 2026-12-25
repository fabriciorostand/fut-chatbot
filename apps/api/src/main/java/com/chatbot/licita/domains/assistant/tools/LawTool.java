package com.chatbot.licita.domains.assistant.tools;

import com.chatbot.licita.domains.chat.ChatRequestContext;
import com.chatbot.licita.rag.MultiQueryRetriever;
import com.chatbot.licita.rag.SourceFormatter;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.document.Document;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class LawTool implements AssistantTool {

    private static final String NOTHING_FOUND = "Nenhum trecho sobre isso foi localizado na base de legislação.";

    private final MultiQueryRetriever multiQueryRetriever;
    private final SourceFormatter sourceFormatter;

    @Tool(description = "Busca trechos da legislação de licitações e contratos: leis, decretos e instruções normativas, vigentes e revogadas. "
            + "Faça uma busca para cada assunto.")
    public String searchLaw(@ToolParam(description = "Pergunta completa, que se entende sem ler a conversa, na grafia certa e com as siglas por extenso, com as normas e os artigos que o usuário citou") String question,
                            ToolContext toolContext) {
        ChatRequestContext chatRequest = ChatRequestContext.of(toolContext);
        chatRequest.showProgress("Consultando a legislação");

        List<Document> provisions = multiQueryRetriever.retrieve(question);
        chatRequest.getDocuments().addAll(provisions);

        return provisions.isEmpty() ? NOTHING_FOUND : sourceFormatter.apply(provisions);
    }

}

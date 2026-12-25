package com.chatbot.licita.domains.challenge;

import com.chatbot.licita.domains.uploadedfile.BiddingFiles;
import com.chatbot.licita.domains.uploadedfile.chunk.FileChunkIndex;
import com.chatbot.licita.domains.uploadedfile.chunk.PageReference;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.AdvisorParams;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.document.Document;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

@Component
@RequiredArgsConstructor
public class ChallengeDeadlineReader {

    private static final int EXCERPTS = 6;
    private static final char FIRST_LETTER = 'A';

    private final FileChunkIndex fileChunkIndex;
    private final ChatClient challengeDeadlineChatClient;
    private final PromptTemplate challengeDeadlineTemplate;

    public FoundDeadline read(BiddingFiles bidding, ChallengeType type) {
        List<Document> excerpts = fileChunkIndex.search("prazo em dias úteis antes da sessão para " + type.getLabel()
                + " do edital e por onde enviar", bidding.fileIds(), EXCERPTS);
        ReadDeadline read = challengeDeadlineChatClient.prompt()
                .user(challengeDeadlineTemplate.render(Map.of("type", type.getLabel(), "excerpts", lettered(excerpts))))
                .advisors(AdvisorParams.ENABLE_NATIVE_STRUCTURED_OUTPUT)
                .call()
                .entity(ReadDeadline.class);

        int position = positionOf(read.excerpt());

        if (position < 0 || position >= excerpts.size()) {
            return FoundDeadline.none();
        }

        return new FoundDeadline(read.businessDays(), read.channel(), PageReference.of(excerpts.get(position)));
    }

    private int positionOf(String letter) {
        if (letter == null || letter.isBlank()) {
            return -1;
        }

        return Character.toUpperCase(letter.strip().charAt(0)) - FIRST_LETTER;
    }

    private String lettered(List<Document> excerpts) {
        return IntStream.range(0, excerpts.size())
                .mapToObj(position -> "Trecho " + (char) (FIRST_LETTER + position) + " [" + PageReference.of(excerpts.get(position)).citation() + "]\n"
                        + excerpts.get(position).getText())
                .collect(Collectors.joining("\n\n"));
    }

}

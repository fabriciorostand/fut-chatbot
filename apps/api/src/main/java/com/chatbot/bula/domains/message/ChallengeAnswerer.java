package com.chatbot.bula.domains.message;

import com.chatbot.bula.domains.challenge.ChallengeMaterial;
import com.chatbot.bula.domains.challenge.ChallengePreparer;
import com.chatbot.bula.domains.chat.ChatRequestContext;
import com.chatbot.bula.domains.chat.FileAnswer;
import com.chatbot.bula.domains.company.CompanyProfileService;
import com.chatbot.bula.domains.message.bidding.BiddingAnswers;
import com.chatbot.bula.domains.uploadedfile.BiddingFiles;
import com.chatbot.bula.domains.uploadedfile.UploadedFileEntity;
import com.chatbot.bula.rag.SourceFormatter;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.document.Document;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

@Component
@RequiredArgsConstructor
public class ChallengeAnswerer {

    private static final String NONE = "nenhum";

    private final ChatClient challengeDraftingChatClient;
    private final ChallengePreparer challengePreparer;
    private final CompanyProfileService companyProfileService;
    private final SourceFormatter sourceFormatter;
    private final BiddingAnswers biddingAnswers;
    private final AnswerStream answerStream;
    private final ChatMemory chatMemory;

    public Flux<String> answer(ChatRequestContext context,
                               String question,
                               List<UploadedFileEntity> messageFiles,
                               List<UUID> previousBiddingIds) {
        return biddingAnswers.answer(context, question, messageFiles, previousBiddingIds,
                (asked, bidding) -> answerAbout(context, asked, bidding));
    }

    private Flux<String> answerAbout(ChatRequestContext context, String question, BiddingFiles bidding) {
        ChallengeMaterial material = challengePreparer.prepare(bidding, question, chatMemory.get(context.getChatId().toString()));
        FileAnswer fileAnswer = new FileAnswer();
        fileAnswer.setChunks(material.citablePages());
        context.getFileAnswers().add(fileAnswer);
        context.setUsedCompanyProfile(true);

        ChatClient.ChatClientRequestSpec prompt = challengeDraftingChatClient.prompt()
                .system(system -> system
                        .param("type", material.type().getLabel())
                        .param("bidding", bidding.description())
                        .param("company", companyProfileService.identification())
                        .param("points", orNone(material.points()))
                        .param("provisions", orNone(sourceFormatter.apply(material.provisions())))
                        .param("deadline", material.deadline().notice()))
                .user(question);

        return answerStream.tokensOf(prompt, context, documents -> {})
                .doFirst(() -> addDocuments(context, material.provisions()))
                .doOnNext(fileAnswer.getText()::append);
    }

    private void addDocuments(ChatRequestContext context, List<Document> provisions) {
        context.setDocuments(Stream.concat(context.getDocuments().stream(), provisions.stream())
                .toList());
    }

    private String orNone(String text) {
        return text.isEmpty() ? NONE : text;
    }

}

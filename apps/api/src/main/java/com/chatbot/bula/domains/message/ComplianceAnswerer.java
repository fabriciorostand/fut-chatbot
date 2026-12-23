package com.chatbot.bula.domains.message;

import com.chatbot.bula.domains.chat.ChatRequestContext;
import com.chatbot.bula.domains.chat.FileAnswer;
import com.chatbot.bula.domains.compliance.Compliance;
import com.chatbot.bula.domains.compliance.ComplianceService;
import com.chatbot.bula.domains.message.bidding.BiddingAnswers;
import com.chatbot.bula.domains.uploadedfile.BiddingFiles;
import com.chatbot.bula.domains.uploadedfile.UploadedFileEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class ComplianceAnswerer {

    private static final String TIGHT_RENEWAL = "Em cada certidão vencida, avise que provavelmente não haverá tempo hábil "
            + "para renová-la antes da sessão.";
    private static final String RENEWAL = "Em cada certidão vencida, diga que ela precisa ser renovada.";

    private final ChatClient complianceChatClient;
    private final ComplianceService complianceService;
    private final BiddingAnswers biddingAnswers;
    private final AnswerStream answerStream;

    public Flux<String> answer(ChatRequestContext context,
                               String question,
                               List<UploadedFileEntity> messageFiles,
                               List<UUID> previousBiddingIds) {
        return biddingAnswers.answer(context, question, messageFiles, previousBiddingIds,
                (asked, bidding) -> answerAbout(context, asked, bidding));
    }

    private Flux<String> answerAbout(ChatRequestContext context, String question, BiddingFiles bidding) {
        Compliance compliance = complianceService.complianceOf(bidding);
        FileAnswer fileAnswer = new FileAnswer();
        fileAnswer.setChunks(compliance.documents());
        context.getFileAnswers().add(fileAnswer);

        ChatClient.ChatClientRequestSpec prompt = complianceChatClient.prompt()
                .system(system -> system
                        .param("renewal", compliance.referenceDate().tightForRenewal() ? TIGHT_RENEWAL : RENEWAL)
                        .param("conference", compliance.describe()))
                .user(question);

        return Flux.just(compliance.referenceDate().note() + "\n\n")
                .concatWith(answerStream.tokensOf(prompt, context, documents -> {}))
                .doOnNext(fileAnswer.getText()::append);
    }

}

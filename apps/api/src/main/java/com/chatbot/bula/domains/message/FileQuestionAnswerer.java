package com.chatbot.bula.domains.message;

import com.chatbot.bula.domains.chat.ChatRequestContext;
import com.chatbot.bula.domains.chat.FileAnswer;
import com.chatbot.bula.domains.message.bidding.BiddingAnswers;
import com.chatbot.bula.domains.uploadedfile.BiddingFiles;
import com.chatbot.bula.domains.uploadedfile.UploadedFileEntity;
import com.chatbot.bula.domains.uploadedfile.chunk.FileChunkRetriever;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class FileQuestionAnswerer {

    private final ChatClient fileQuestionChatClient;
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
        FileAnswer fileAnswer = new FileAnswer();
        context.getFileAnswers().add(fileAnswer);

        ChatClient.ChatClientRequestSpec prompt = fileQuestionChatClient.prompt()
                .user(question)
                .advisors(advisors -> advisors.param(FileChunkRetriever.FILE_IDS, bidding.fileIds()));

        return answerStream.tokensOf(prompt, context, fileAnswer::setChunks)
                .doOnNext(fileAnswer.getText()::append);
    }

}

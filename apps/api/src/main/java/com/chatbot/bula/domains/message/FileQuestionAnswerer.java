package com.chatbot.bula.domains.message;

import com.chatbot.bula.domains.chat.ChatRequestContext;
import com.chatbot.bula.domains.chat.FileAnswer;
import com.chatbot.bula.domains.message.bidding.BiddingChooser;
import com.chatbot.bula.domains.uploadedfile.BiddingFiles;
import com.chatbot.bula.domains.uploadedfile.UploadedFileEntity;
import com.chatbot.bula.domains.uploadedfile.UploadedFileService;
import com.chatbot.bula.domains.uploadedfile.chunk.FileChunkRetriever;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class FileQuestionAnswerer {

    private final ChatClient fileQuestionChatClient;
    private final UploadedFileService uploadedFileService;
    private final BiddingChooser biddingChooser;
    private final AnswerStream answerStream;
    private final PromptTemplate missingFileTemplate;
    private final PromptTemplate biddingChoiceTemplate;

    public Flux<String> answer(ChatRequestContext context,
                               String question,
                               List<UploadedFileEntity> messageFiles,
                               List<UUID> previousBiddingIds) {
        List<BiddingFiles> biddings = uploadedFileService.biddingsInChat(context.getChatId());

        if (biddings.isEmpty()) {
            return Flux.just(missingFileTemplate.render());
        }

        List<BiddingFiles> chosen = biddingChooser.choose(question, biddings, messageFiles, previousBiddingIds);

        if (chosen.isEmpty()) {
            return Flux.just(choiceQuestion(biddings));
        }

        chosen.stream()
                .map(BiddingFiles::bidding)
                .filter(Objects::nonNull)
                .forEach(context.getBiddings()::add);

        String asked = Objects.requireNonNullElse(context.getResumedQuestion(), question);

        if (chosen.size() == 1) {
            return answerAbout(context, asked, chosen.get(0));
        }

        return Flux.fromIterable(chosen)
                .index()
                .concatMap(entry -> Flux.just(headerOf(entry.getT1(), entry.getT2()))
                        .concatWith(answerAbout(context, asked, entry.getT2())));
    }

    public Optional<String> pendingQuestion(List<MessageEntity> lastMessages, String question) {
        boolean askedForBidding = !question.isBlank()
                && lastMessages.size() == 2
                && lastMessages.get(0).getSender() == MessageSender.ASSISTANT
                && lastMessages.get(0).getContent().startsWith(choiceQuestionStart());

        if (!askedForBidding) {
            return Optional.empty();
        }

        return Optional.of(lastMessages.get(1).getContent());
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

    private String headerOf(long position, BiddingFiles bidding) {
        String separator = position == 0 ? "" : "\n\n";

        return separator + "**" + bidding.label() + "**\n\n";
    }

    private String choiceQuestion(List<BiddingFiles> biddings) {
        String list = biddings.stream()
                .map(bidding -> "- " + bidding.label())
                .collect(Collectors.joining("\n"));

        return biddingChoiceTemplate.render(Map.of("biddings", list));
    }

    private String choiceQuestionStart() {
        return biddingChoiceTemplate.getTemplate()
                .lines()
                .findFirst()
                .orElseThrow();
    }

}

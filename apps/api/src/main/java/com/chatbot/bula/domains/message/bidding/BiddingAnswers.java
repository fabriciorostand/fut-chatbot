package com.chatbot.bula.domains.message.bidding;

import com.chatbot.bula.domains.chat.ChatRequestContext;
import com.chatbot.bula.domains.message.MessageEntity;
import com.chatbot.bula.domains.message.MessageSender;
import com.chatbot.bula.domains.uploadedfile.BiddingFiles;
import com.chatbot.bula.domains.uploadedfile.UploadedFileEntity;
import com.chatbot.bula.domains.uploadedfile.UploadedFileService;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class BiddingAnswers {

    private final UploadedFileService uploadedFileService;
    private final BiddingChooser biddingChooser;
    private final PromptTemplate missingFileTemplate;
    private final PromptTemplate biddingChoiceTemplate;

    public Flux<String> answer(ChatRequestContext context,
                               String question,
                               List<UploadedFileEntity> messageFiles,
                               List<UUID> previousBiddingIds,
                               BiFunction<String, BiddingFiles, Flux<String>> answerAbout) {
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
        List<Flux<String>> answers = chosen.stream()
                .map(bidding -> answerAbout.apply(asked, bidding))
                .toList();

        if (chosen.size() == 1) {
            return answers.get(0);
        }

        return Flux.range(0, chosen.size())
                .concatMap(position -> Flux.just(headerOf(position, chosen.get(position)))
                        .concatWith(answers.get(position)));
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

    private String headerOf(int position, BiddingFiles bidding) {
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

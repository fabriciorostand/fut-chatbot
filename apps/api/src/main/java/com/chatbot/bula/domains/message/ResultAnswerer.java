package com.chatbot.bula.domains.message;

import com.chatbot.bula.domains.bidding.BiddingEntity;
import com.chatbot.bula.domains.bidding.BiddingRepository;
import com.chatbot.bula.domains.biddingresult.AskedBidding;
import com.chatbot.bula.domains.biddingresult.AskedBiddingReader;
import com.chatbot.bula.domains.biddingresult.BiddingOutcome;
import com.chatbot.bula.domains.biddingresult.BiddingOutcomeDescription;
import com.chatbot.bula.domains.biddingresult.BiddingResultService;
import com.chatbot.bula.domains.biddingresult.OutcomeStatus;
import com.chatbot.bula.domains.chat.ChatRequestContext;
import com.chatbot.bula.domains.message.bidding.BiddingAnswers;
import com.chatbot.bula.domains.uploadedfile.BiddingFiles;
import com.chatbot.bula.domains.uploadedfile.UploadedFileEntity;
import com.chatbot.bula.domains.uploadedfile.UploadedFileService;
import com.chatbot.bula.domains.uploadedfile.identification.IdentificationModel;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class ResultAnswerer {

    private final ChatClient resultsChatClient;
    private final AskedBiddingReader askedBiddingReader;
    private final BiddingResultService biddingResultService;
    private final BiddingOutcomeDescription biddingOutcomeDescription;
    private final BiddingRepository biddingRepository;
    private final UploadedFileService uploadedFileService;
    private final IdentificationModel identificationModel;
    private final BiddingAnswers biddingAnswers;
    private final AnswerStream answerStream;
    private final ChatMemory chatMemory;

    public Flux<String> answer(ChatRequestContext context,
                               String question,
                               List<UploadedFileEntity> messageFiles,
                               List<UUID> previousBiddingIds) {
        AskedBidding asked = askedBiddingReader.read(question, chatMemory.get(context.getChatId().toString()), biddingRepository.findAllById(previousBiddingIds));
        List<BiddingFiles> biddings = uploadedFileService.biddingsInChat(context.getChatId());

        if (isAboutFiles(asked, biddings)) {
            return biddingAnswers.answer(context, question, messageFiles, previousBiddingIds,
                    (askedQuestion, bidding) -> answerAbout(context, askedQuestion, bidding));
        }

        return answerAbout(context, question, asked);
    }

    private boolean isAboutFiles(AskedBidding asked, List<BiddingFiles> biddings) {
        if (asked.controlNumber().isEmpty() && !asked.hasNumber()) {
            return !biddings.isEmpty();
        }

        return biddings.stream()
                .map(BiddingFiles::bidding)
                .filter(Objects::nonNull)
                .anyMatch(bidding -> isSame(asked, bidding));
    }

    private boolean isSame(AskedBidding asked, BiddingEntity bidding) {
        if (asked.controlNumber().isPresent()) {
            return asked.controlNumber().get().text().equals(bidding.getPncpNumber());
        }

        return asked.hasNumberOf(bidding)
                && (asked.agencyNames().isEmpty()
                || asked.agencyNames().stream().anyMatch(name -> identificationModel.isSameAgency(name, bidding.getAgencyName())));
    }

    private Flux<String> answerAbout(ChatRequestContext context, String question, BiddingFiles bidding) {
        BiddingOutcome outcome = Optional.ofNullable(bidding.bidding())
                .map(biddingResultService::outcomeOf)
                .orElse(BiddingOutcome.without(OutcomeStatus.NOT_FOUND));

        if (outcome.isPublished()) {
            context.getPncpNumbers().add(bidding.bidding().getPncpNumber());
        }

        return describe(context, question, question, bidding.description(), outcome);
    }

    private Flux<String> answerAbout(ChatRequestContext context, String question, AskedBidding asked) {
        BiddingOutcome outcome = biddingResultService.outcomeOf(asked);

        if (!outcome.isPublished()) {
            return describe(context, question, asked.fullQuestion(), asked.description(), outcome);
        }

        context.getBiddings().add(outcome.bidding());
        context.getPncpNumbers().add(outcome.bidding().getPncpNumber());

        return describe(context, question, asked.fullQuestion(), outcome.bidding().description(), outcome);
    }

    private String optionsOf(BiddingOutcome outcome) {
        return outcome.options().isEmpty() ? "" : "\n\n" + biddingOutcomeDescription.describe(outcome);
    }

    private void remember(ChatRequestContext context, String message, String answer) {
        List<Message> messages = List.of(new UserMessage(message), new AssistantMessage(answer));

        chatMemory.add(context.getChatId().toString(), messages);
    }

    private Flux<String> describe(ChatRequestContext context, String message, String question, String bidding, BiddingOutcome outcome) {
        ChatClient.ChatClientRequestSpec prompt = resultsChatClient.prompt()
                .system(system -> system
                        .param("bidding", bidding)
                        .param("outcome", biddingOutcomeDescription.describe(outcome)))
                .user(question);

        StringBuilder answer = new StringBuilder();

        return answerStream.tokensOf(prompt, context, documents -> {})
                .doOnNext(answer::append)
                .doOnComplete(() -> remember(context, message, answer + optionsOf(outcome)));
    }

}

package com.chatbot.bula.domains.message;

import com.chatbot.bula.domains.bidding.BiddingEntity;
import com.chatbot.bula.domains.bidding.BiddingRepository;
import com.chatbot.bula.domains.bidding.similar.SimilarBiddingDescription;
import com.chatbot.bula.domains.bidding.similar.SimilarBiddingFinder;
import com.chatbot.bula.domains.bidding.similar.SoughtSubjectReader;
import com.chatbot.bula.domains.chat.ChatRequestContext;
import com.chatbot.bula.domains.message.bidding.BiddingAnswers;
import com.chatbot.bula.domains.uploadedfile.UploadedFileEntity;
import com.chatbot.bula.domains.uploadedfile.UploadedFileService;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class SimilarBiddingAnswerer {

    private static final String UNKNOWN = "não informado";
    private static final String NOT_SEARCHED = "A busca não foi feita, porque falta saber o que procurar.";

    private final ChatClient similarBiddingsChatClient;
    private final SoughtSubjectReader soughtSubjectReader;
    private final SimilarBiddingFinder similarBiddingFinder;
    private final SimilarBiddingDescription similarBiddingDescription;
    private final BiddingRepository biddingRepository;
    private final UploadedFileService uploadedFileService;
    private final BiddingAnswers biddingAnswers;
    private final AnswerStream answerStream;
    private final AnswerMemory answerMemory;

    public Flux<String> answer(ChatRequestContext context,
                               String question,
                               List<UploadedFileEntity> messageFiles,
                               List<UUID> previousBiddingIds) {
        String subject = soughtSubjectReader.read(question);

        if (!subject.isBlank()) {
            return answerAbout(context, question, subject, List.of());
        }

        if (uploadedFileService.biddingsInChat(context.getChatId()).isEmpty()) {
            return answerLikePrevious(context, question, biddingRepository.findAllById(previousBiddingIds));
        }

        return biddingAnswers.answer(context, question, messageFiles, previousBiddingIds,
                (askedQuestion, bidding) -> answerLike(context, askedQuestion, Optional.ofNullable(bidding.bidding())));
    }

    private Flux<String> answerLikePrevious(ChatRequestContext context, String question, List<BiddingEntity> previous) {
        if (previous.size() != 1) {
            return answerLike(context, question, Optional.empty());
        }

        context.getBiddings().add(previous.get(0));

        return answerLike(context, question, Optional.of(previous.get(0)));
    }

    private Flux<String> answerLike(ChatRequestContext context, String question, Optional<BiddingEntity> reference) {
        return reference.filter(bidding -> bidding.getObject() != null)
                .map(bidding -> answerAbout(context, question, bidding.getObject(), List.of(bidding.getId())))
                .orElseGet(() -> describe(context, question, UNKNOWN, NOT_SEARCHED));
    }

    private Flux<String> answerAbout(ChatRequestContext context, String question, String sought, List<UUID> excludedIds) {
        List<BiddingEntity> similar = similarBiddingFinder.find(sought, excludedIds);

        context.getBiddings().addAll(similar);
        similar.stream()
                .map(BiddingEntity::getPncpNumber)
                .filter(Objects::nonNull)
                .forEach(context.getPncpNumbers()::add);

        return describe(context, question, sought, similarBiddingDescription.describe(similar));
    }

    private Flux<String> describe(ChatRequestContext context, String question, String sought, String biddings) {
        ChatClient.ChatClientRequestSpec prompt = similarBiddingsChatClient.prompt()
                .system(system -> system
                        .param("sought", sought)
                        .param("biddings", biddings))
                .user(question);

        StringBuilder answer = new StringBuilder();

        return answerStream.tokensOf(prompt, context, documents -> {})
                .doOnNext(answer::append)
                .doOnComplete(() -> answerMemory.remember(context.getChatId(), question, answer.toString()));
    }

}

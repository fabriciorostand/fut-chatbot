package com.chatbot.licita.domains.chat;

import com.chatbot.licita.domains.bidding.BiddingEntity;
import com.chatbot.licita.domains.uploadedfile.BiddingFiles;
import io.micrometer.observation.Observation;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.document.Document;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Getter
@Setter
public class ChatRequestContext extends Observation.Context {

    private static final String TOOL_CONTEXT_KEY = "chatRequest";

    private final String question;
    private UUID chatId;
    private List<BiddingFiles> availableBiddings = List.of();
    private boolean usedCompanyProfile;
    private String collectiveAgreement;
    private final StringBuilder answer = new StringBuilder();
    private final List<Document> documents = new ArrayList<>();
    private final List<Document> filePages = new ArrayList<>();
    private final Set<BiddingEntity> biddings = new LinkedHashSet<>();
    private final Set<String> costSheets = new LinkedHashSet<>();
    private final Set<String> pncpNumbers = new LinkedHashSet<>();
    @Getter(AccessLevel.NONE)
    private final Sinks.Many<String> progress = Sinks.many()
            .unicast()
            .onBackpressureBuffer();

    public ChatRequestContext(String question) {
        this.question = question;
    }

    public static ChatRequestContext of(ToolContext toolContext) {
        return (ChatRequestContext) toolContext.getContext().get(TOOL_CONTEXT_KEY);
    }

    public Map<String, Object> toToolContext() {
        return Map.of(TOOL_CONTEXT_KEY, this);
    }

    public Optional<BiddingFiles> chooseBidding(int number) {
        if (number < 1 || number > availableBiddings.size()) {
            return Optional.empty();
        }

        BiddingFiles chosen = availableBiddings.get(number - 1);
        addBidding(chosen.bidding());

        return Optional.of(chosen);
    }

    public void addBidding(BiddingEntity bidding) {
        if (bidding != null) {
            biddings.add(bidding);
        }
    }

    public void addPublished(BiddingEntity bidding) {
        addBidding(bidding);
        pncpNumbers.add(bidding.getPncpNumber());
    }

    public Flux<String> progressSteps() {
        return progress.asFlux();
    }

    public void showProgress(String step) {
        progress.tryEmitNext(step);
    }

    public void finishProgress() {
        progress.tryEmitComplete();
    }

}

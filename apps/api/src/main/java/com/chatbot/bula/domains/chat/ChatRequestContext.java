package com.chatbot.bula.domains.chat;

import com.chatbot.bula.domains.bidding.BiddingEntity;
import io.micrometer.observation.Observation;
import lombok.Getter;
import lombok.Setter;
import org.springframework.ai.document.Document;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Getter
@Setter
public class ChatRequestContext extends Observation.Context {

    private String question;
    private String resumedQuestion;
    private boolean usedCompanyProfile;
    private String collectiveAgreement;
    private final StringBuilder answer = new StringBuilder();
    private UUID chatId;
    private List<Document> documents = List.of();
    private final List<FileAnswer> fileAnswers = new ArrayList<>();
    private final Set<BiddingEntity> biddings = new LinkedHashSet<>();
    private final List<String> costSheets = new ArrayList<>();
    private final List<String> pncpNumbers = new ArrayList<>();

    public ChatRequestContext(String question) {
        this.question = question;
    }

}

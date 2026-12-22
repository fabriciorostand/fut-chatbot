package com.chatbot.bula.domains.challenge;

import com.chatbot.bula.domains.clause.ClauseEntity;
import com.chatbot.bula.domains.clause.ClauseService;
import com.chatbot.bula.domains.clause.RiskLevel;
import com.chatbot.bula.domains.inconsistency.InconsistencyEntity;
import com.chatbot.bula.domains.inconsistency.InconsistencyService;
import com.chatbot.bula.domains.uploadedfile.BiddingFiles;
import com.chatbot.bula.domains.uploadedfile.chunk.FileChunkIndex;
import com.chatbot.bula.domains.uploadedfile.chunk.PageReference;
import com.chatbot.bula.rag.ProvisionIndex;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.document.Document;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class ChallengePreparer {

    private static final int EXCERPTS_OF_POINT = 6;
    private static final int PROVISIONS_PER_POINT = 3;

    private final ChallengeInterpreter challengeInterpreter;
    private final ChallengeDeadlines challengeDeadlines;
    private final ClauseService clauseService;
    private final InconsistencyService inconsistencyService;
    private final FileChunkIndex fileChunkIndex;
    private final ProvisionIndex provisionIndex;

    public ChallengeMaterial prepare(BiddingFiles bidding, String question, List<Message> conversation) {
        UnderstoodChallenge challenge = challengeInterpreter.understand(question, conversation);
        ChallengeDeadline deadline = challengeDeadlines.of(bidding, challenge.type());

        if (challenge.citesAPoint()) {
            return aboutPoint(bidding, challenge, deadline);
        }

        if (challenge.type() == ChallengeType.IMPUGNATION) {
            return aboutIllegalClauses(bidding, deadline);
        }

        return aboutInconsistencies(bidding, deadline);
    }

    private ChallengeMaterial aboutPoint(BiddingFiles bidding, UnderstoodChallenge challenge, ChallengeDeadline deadline) {
        List<Document> excerpts = fileChunkIndex.search(challenge.point(), bidding.fileIds(), EXCERPTS_OF_POINT);
        List<Document> provisions = challenge.type() == ChallengeType.IMPUGNATION
                ? provisionsAbout(List.of(challenge.point()), bidding)
                : List.of();
        String points = challenge.point() + "\n\nTrechos do edital:\n" + excerpts.stream()
                .map(excerpt -> "[" + PageReference.of(excerpt).citation() + "]\n" + excerpt.getText())
                .collect(Collectors.joining("\n\n"));

        return new ChallengeMaterial(challenge.type(), points, excerpts, provisions, deadline);
    }

    private ChallengeMaterial aboutIllegalClauses(BiddingFiles bidding, ChallengeDeadline deadline) {
        List<ClauseEntity> clauses = clauseService.clausesOf(bidding)
                .stream()
                .filter(clause -> clause.getRiskLevel() == RiskLevel.ILLEGAL_SIGN)
                .toList();
        String points = clauses.stream()
                .map(ClauseEntity::describe)
                .collect(Collectors.joining("\n"));
        List<Document> chunks = clauses.stream()
                .map(ClauseEntity::document)
                .toList();
        List<String> subjects = chunks.stream()
                .map(Document::getText)
                .toList();

        return new ChallengeMaterial(ChallengeType.IMPUGNATION, points, chunks, provisionsAbout(subjects, bidding), deadline);
    }

    private ChallengeMaterial aboutInconsistencies(BiddingFiles bidding, ChallengeDeadline deadline) {
        List<InconsistencyEntity> inconsistencies = inconsistencyService.inconsistenciesOf(bidding);
        String points = inconsistencies.stream()
                .map(InconsistencyEntity::describe)
                .collect(Collectors.joining("\n\n"));
        List<Document> chunks = inconsistencies.stream()
                .flatMap(inconsistency -> inconsistency.documents().stream())
                .toList();

        return new ChallengeMaterial(ChallengeType.CLARIFICATION, points, chunks, List.of(), deadline);
    }

    private List<Document> provisionsAbout(List<String> subjects, BiddingFiles bidding) {
        List<String> laws = clauseService.governingLawsOf(bidding);

        return subjects.stream()
                .flatMap(subject -> provisionIndex.search(subject, laws, PROVISIONS_PER_POINT).stream())
                .collect(Collectors.toMap(Document::getId, document -> document, (first, second) -> first, LinkedHashMap::new))
                .values()
                .stream()
                .toList();
    }

}

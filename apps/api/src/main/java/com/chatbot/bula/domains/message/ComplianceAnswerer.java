package com.chatbot.bula.domains.message;

import com.chatbot.bula.domains.chat.ChatRequestContext;
import com.chatbot.bula.domains.chat.FileAnswer;
import com.chatbot.bula.domains.compliance.Compliance;
import com.chatbot.bula.domains.compliance.ComplianceService;
import com.chatbot.bula.domains.compliance.ComplianceSituation;
import com.chatbot.bula.domains.compliance.RequirementComparison;
import com.chatbot.bula.domains.message.bidding.BiddingAnswers;
import com.chatbot.bula.domains.uploadedfile.BiddingFiles;
import com.chatbot.bula.domains.uploadedfile.UploadedFileEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.document.Document;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class ComplianceAnswerer {

    private static final List<ComplianceSituation> PROBLEMS = List.of(
            ComplianceSituation.FAILS,
            ComplianceSituation.RESOLVABLE,
            ComplianceSituation.NO_PROFILE_DATA
    );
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
        fileAnswer.setChunks(documentsOf(compliance.comparisons()));
        context.getFileAnswers().add(fileAnswer);

        ChatClient.ChatClientRequestSpec prompt = complianceChatClient.prompt()
                .system(system -> system
                        .param("renewal", compliance.referenceDate().tightForRenewal() ? TIGHT_RENEWAL : RENEWAL)
                        .param("conference", conferenceOf(compliance.comparisons())))
                .user(question);

        return Flux.just(compliance.referenceDate().note() + "\n\n")
                .concatWith(answerStream.tokensOf(prompt, context, documents -> {}))
                .doOnNext(fileAnswer.getText()::append);
    }

    private List<Document> documentsOf(List<RequirementComparison> comparisons) {
        return comparisons.stream()
                .map(comparison -> comparison.requirement().document())
                .toList();
    }

    private String conferenceOf(List<RequirementComparison> comparisons) {
        Map<ComplianceSituation, List<RequirementComparison>> bySituation = comparisons.stream()
                .collect(Collectors.groupingBy(RequirementComparison::situation,
                        () -> new EnumMap<>(ComplianceSituation.class),
                        Collectors.toList()));
        String count = bySituation.entrySet()
                .stream()
                .map(entry -> "- " + entry.getKey().getLabel() + ": " + entry.getValue().size())
                .collect(Collectors.joining("\n"));
        String problems = PROBLEMS.stream()
                .filter(bySituation::containsKey)
                .map(situation -> sectionOf(situation, bySituation.get(situation)))
                .collect(Collectors.joining("\n\n"));

        return "## Contagem\n" + count + "\n\n" + problems;
    }

    private String sectionOf(ComplianceSituation situation, List<RequirementComparison> comparisons) {
        String items = comparisons.stream()
                .map(comparison -> "- " + comparison.requirement().getDescription() + " Motivo: " + comparison.reason()
                        + " (" + comparison.requirement().reference().citation() + ")")
                .collect(Collectors.joining("\n"));

        return "## " + situation.getLabel() + "\n" + items;
    }

}

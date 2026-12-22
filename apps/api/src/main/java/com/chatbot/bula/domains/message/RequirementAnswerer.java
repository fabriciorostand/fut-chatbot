package com.chatbot.bula.domains.message;

import com.chatbot.bula.domains.chat.ChatRequestContext;
import com.chatbot.bula.domains.chat.FileAnswer;
import com.chatbot.bula.domains.message.bidding.BiddingAnswers;
import com.chatbot.bula.domains.requirement.RequirementCategory;
import com.chatbot.bula.domains.requirement.RequirementEntity;
import com.chatbot.bula.domains.requirement.RequirementService;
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
public class RequirementAnswerer {

    private final ChatClient requirementsChatClient;
    private final RequirementService requirementService;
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
        List<RequirementEntity> requirements = requirementService.requirementsOf(bidding);
        FileAnswer fileAnswer = new FileAnswer();
        fileAnswer.setChunks(documentsOf(requirements));
        context.getFileAnswers().add(fileAnswer);

        ChatClient.ChatClientRequestSpec prompt = requirementsChatClient.prompt()
                .system(system -> system.param("requirements", listOf(requirements)))
                .user(question);

        return answerStream.tokensOf(prompt, context, documents -> {})
                .doOnNext(fileAnswer.getText()::append);
    }

    private List<Document> documentsOf(List<RequirementEntity> requirements) {
        return requirements.stream()
                .map(requirement -> Document.builder()
                        .text(requirement.getDescription())
                        .metadata(requirement.reference().toMetadata())
                        .build())
                .toList();
    }

    private String listOf(List<RequirementEntity> requirements) {
        Map<RequirementCategory, List<RequirementEntity>> byCategory = requirements.stream()
                .collect(Collectors.groupingBy(RequirementEntity::getCategory,
                        () -> new EnumMap<>(RequirementCategory.class),
                        Collectors.toList()));

        return byCategory.entrySet()
                .stream()
                .map(entry -> sectionOf(entry.getKey(), entry.getValue()))
                .collect(Collectors.joining("\n\n"));
    }

    private String sectionOf(RequirementCategory category, List<RequirementEntity> requirements) {
        String items = requirements.stream()
                .map(requirement -> "- " + requirement.getDescription() + " (" + requirement.reference().citation() + ")")
                .collect(Collectors.joining("\n"));

        return "## " + category.getLabel() + "\n" + items;
    }

}

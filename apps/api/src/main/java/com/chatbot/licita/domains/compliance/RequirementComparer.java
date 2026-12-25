package com.chatbot.licita.domains.compliance;

import com.chatbot.licita.domains.requirement.RequirementEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

@Component
@RequiredArgsConstructor
public class RequirementComparer {

    private final ChatClient requirementsComparisonChatClient;

    public ReadComparisons compare(String bidding, String profile, List<RequirementEntity> requirements) {
        return requirementsComparisonChatClient.prompt()
                .user(textOf(bidding, profile, requirements))
                .call()
                .entity(ReadComparisons.class);
    }

    private String textOf(String bidding, String profile, List<RequirementEntity> requirements) {
        String items = IntStream.range(0, requirements.size())
                .mapToObj(index -> itemOf(index + 1, requirements.get(index)))
                .collect(Collectors.joining("\n"));

        return "Certame: " + bidding + "\n\nPerfil da empresa:\n" + profile + "\n\nRequisitos:\n" + items;
    }

    private String itemOf(int number, RequirementEntity requirement) {
        return number + ". [" + requirement.getCategory().getLabel() + "] " + requirement.getDescription();
    }

}

package com.chatbot.licita.domains.biddingresult.pncp;

import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.AdvisorParams;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

@Component
@RequiredArgsConstructor
public class AgencyChooser {

    private final ChatClient publishedBiddingChatClient;
    private final PromptTemplate agencyChoiceTemplate;

    public Optional<String> choose(String asked, List<String> registeredNames) {
        String list = IntStream.range(0, registeredNames.size())
                .mapToObj(index -> index + 1 + ". " + registeredNames.get(index))
                .collect(Collectors.joining("\n"));

        AgencyChoice choice = publishedBiddingChatClient.prompt()
                .user(agencyChoiceTemplate.render(Map.of("asked", asked, "names", list)))
                .advisors(AdvisorParams.ENABLE_NATIVE_STRUCTURED_OUTPUT)
                .call()
                .entity(AgencyChoice.class);

        return IntStream.range(0, registeredNames.size())
                .filter(index -> index + 1 == choice.position())
                .mapToObj(registeredNames::get)
                .findFirst();
    }

}

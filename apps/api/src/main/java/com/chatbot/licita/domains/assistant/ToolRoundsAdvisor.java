package com.chatbot.licita.domains.assistant;

import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.advisor.ToolCallingAdvisor;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisorChain;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.model.tool.ToolCallingManager;

import java.util.List;
import java.util.stream.Stream;

public class ToolRoundsAdvisor extends ToolCallingAdvisor {

    private final int maxRounds;
    private final String lastRoundMessage;

    public ToolRoundsAdvisor(ToolCallingManager toolCallingManager, int maxRounds, String lastRoundMessage) {
        super(toolCallingManager, DEFAULT_TOOL_EXECUTION_ELIGIBILITY_CHECKER, DEFAULT_ORDER, true);
        this.maxRounds = maxRounds;
        this.lastRoundMessage = lastRoundMessage;
    }

    @Override
    protected ChatClientRequest doBeforeStream(ChatClientRequest request, StreamAdvisorChain chain) {
        if (roundsIn(request.prompt()) < maxRounds) {
            return request;
        }

        return request.mutate()
                .prompt(withoutTools(request.prompt()))
                .build();
    }

    private long roundsIn(Prompt prompt) {
        return prompt.getInstructions()
                .stream()
                .filter(ToolResponseMessage.class::isInstance)
                .count();
    }

    private Prompt withoutTools(Prompt prompt) {
        ToolCallingChatOptions options = ((ToolCallingChatOptions) prompt.getOptions())
                .mutate()
                .toolCallbacks(List.of())
                .build();
        List<Message> messages = Stream.concat(prompt.getInstructions().stream(), Stream.of(new UserMessage(lastRoundMessage)))
                .toList();

        return new Prompt(messages, options);
    }

}

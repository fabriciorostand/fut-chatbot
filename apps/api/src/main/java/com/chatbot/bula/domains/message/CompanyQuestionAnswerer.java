package com.chatbot.bula.domains.message;

import com.chatbot.bula.domains.chat.ChatRequestContext;
import com.chatbot.bula.domains.company.CompanyProfileService;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

@Component
@RequiredArgsConstructor
public class CompanyQuestionAnswerer {

    private final ChatClient companyQuestionChatClient;
    private final CompanyProfileService companyProfileService;
    private final AnswerStream answerStream;

    public Flux<String> answer(ChatRequestContext context, String question) {
        context.setUsedCompanyProfile(true);

        ChatClient.ChatClientRequestSpec prompt = companyQuestionChatClient.prompt()
                .system(system -> system.param("profile", companyProfileService.describe()))
                .user(question);

        return answerStream.tokensOf(prompt, context, documents -> {});
    }

}

package com.chatbot.licita.domains.requirement;

import com.chatbot.licita.domains.uploadedfile.UploadedFileEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class RequirementReader {

    private final ChatClient requirementsReadingChatClient;

    public ReadRequirements read(List<UploadedFileEntity> files) {
        return requirementsReadingChatClient.prompt()
                .user(files.stream()
                        .map(UploadedFileEntity::labeledText)
                        .collect(Collectors.joining("\n\n")))
                .call()
                .entity(ReadRequirements.class);
    }

}

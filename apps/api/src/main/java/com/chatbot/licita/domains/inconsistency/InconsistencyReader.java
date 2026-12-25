package com.chatbot.licita.domains.inconsistency;

import com.chatbot.licita.domains.uploadedfile.UploadedFileEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class InconsistencyReader {

    private final ChatClient inconsistenciesReadingChatClient;

    public ReadInconsistencies read(List<UploadedFileEntity> files) {
        return inconsistenciesReadingChatClient.prompt()
                .user(files.stream()
                        .map(UploadedFileEntity::labeledText)
                        .collect(Collectors.joining("\n\n")))
                .call()
                .entity(ReadInconsistencies.class);
    }

}

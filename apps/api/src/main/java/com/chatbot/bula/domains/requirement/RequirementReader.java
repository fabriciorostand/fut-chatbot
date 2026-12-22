package com.chatbot.bula.domains.requirement;

import com.chatbot.bula.domains.uploadedfile.UploadedFileEntity;
import com.chatbot.bula.domains.uploadedfile.UploadedFilePageEntity;
import com.chatbot.bula.domains.uploadedfile.chunk.PageReference;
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
                .user(textOf(files))
                .call()
                .entity(ReadRequirements.class);
    }

    private String textOf(List<UploadedFileEntity> files) {
        return files.stream()
                .flatMap(file -> file.getPages()
                        .stream()
                        .map(page -> pageOf(file, page)))
                .collect(Collectors.joining("\n\n"));
    }

    private String pageOf(UploadedFileEntity file, UploadedFilePageEntity page) {
        PageReference reference = new PageReference(file.getName(), file.label(), page.getPageNumber());

        return "[" + reference.citation() + "]\n" + page.getContent();
    }

}

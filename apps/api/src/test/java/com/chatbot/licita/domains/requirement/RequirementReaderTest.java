package com.chatbot.licita.domains.requirement;

import com.chatbot.licita.domains.uploadedfile.UploadedFileEntity;
import com.chatbot.licita.domains.uploadedfile.UploadedFilePageEntity;
import com.chatbot.licita.domains.uploadedfile.UploadedFileType;
import org.junit.jupiter.api.Test;
import org.mockito.Answers;
import org.springframework.ai.chat.client.ChatClient;

import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class RequirementReaderTest {

    private final ChatClient chatClient = mock(ChatClient.class, Answers.RETURNS_DEEP_STUBS);
    private final RequirementReader requirementReader = new RequirementReader(chatClient);

    @Test
    void sendsEveryPageWithItsFileAndNumber() {
        UploadedFileEntity notice = file(UploadedFileType.NOTICE, "Da habilitação", "Qualificação técnica");
        UploadedFileEntity terms = file(UploadedFileType.TERMS_OF_REFERENCE, "Atestados");

        requirementReader.read(List.of(notice, terms));

        verify(chatClient.prompt()).user("""
                [edital, p. 1]
                Da habilitação

                [edital, p. 2]
                Qualificação técnica

                [TR, p. 1]
                Atestados""");
    }

    private UploadedFileEntity file(UploadedFileType type, String... contents) {
        UploadedFileEntity file = new UploadedFileEntity();
        file.setType(type);

        for (int number = 1; number <= contents.length; number++) {
            UploadedFilePageEntity page = new UploadedFilePageEntity();
            page.setPageNumber(number);
            page.setContent(contents[number - 1]);
            file.getPages().add(page);
        }

        return file;
    }

}

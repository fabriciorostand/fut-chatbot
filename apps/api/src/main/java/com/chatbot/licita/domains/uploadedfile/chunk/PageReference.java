package com.chatbot.licita.domains.uploadedfile.chunk;

import com.chatbot.licita.domains.uploadedfile.UploadedFileType;
import org.springframework.ai.document.Document;

import java.util.Map;

public record PageReference(

        String fileName,
        String fileLabel,
        int page

) {

    private static final String FILE_NAME = "fileName";
    private static final String FILE_LABEL = "fileLabel";
    private static final String PAGE = "page";

    public static PageReference of(String fileName, String fileType, int page) {
        UploadedFileType type = fileType == null ? null : UploadedFileType.valueOf(fileType);

        return new PageReference(fileName, UploadedFileType.labelOf(type), page);
    }

    public static PageReference of(Document chunk) {
        Map<String, Object> metadata = chunk.getMetadata();

        return new PageReference((String) metadata.get(FILE_NAME), (String) metadata.get(FILE_LABEL), (int) metadata.get(PAGE));
    }

    public Map<String, Object> toMetadata() {
        return Map.of(FILE_NAME, fileName, FILE_LABEL, fileLabel, PAGE, page);
    }

    public String citation() {
        return fileLabel + ", p. " + page;
    }

    public String source() {
        return fileName + ", p. " + page;
    }

}

package com.chatbot.licita.domains.uploadedfile;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.Optional;

@Getter
@RequiredArgsConstructor
public enum UploadedFileType {

    NOTICE("edital"),
    TERMS_OF_REFERENCE("TR"),
    NOTICE_WITH_TERMS("edital"),
    COST_SHEET("planilha de custos");

    private static final String UNIDENTIFIED_FILE = "arquivo";

    private final String label;

    public static String labelOf(UploadedFileType type) {
        return type == null ? UNIDENTIFIED_FILE : type.getLabel();
    }

    public static Optional<UploadedFileType> of(int noticeStartPage, int termsStartPage) {
        if (noticeStartPage == 0 && termsStartPage == 0) {
            return Optional.empty();
        }

        if (termsStartPage == 0) {
            return Optional.of(NOTICE);
        }

        if (noticeStartPage == 0 || noticeStartPage == termsStartPage) {
            return Optional.of(TERMS_OF_REFERENCE);
        }

        return Optional.of(NOTICE_WITH_TERMS);
    }

    public boolean hasNotice() {
        return this == NOTICE || this == NOTICE_WITH_TERMS;
    }

}

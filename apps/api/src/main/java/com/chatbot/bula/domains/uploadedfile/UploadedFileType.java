package com.chatbot.bula.domains.uploadedfile;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.Optional;

@Getter
@RequiredArgsConstructor
public enum UploadedFileType {

    NOTICE("edital"),
    TERMS_OF_REFERENCE("TR"),
    NOTICE_WITH_TERMS("edital");

    private final String label;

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
        return this != TERMS_OF_REFERENCE;
    }

}

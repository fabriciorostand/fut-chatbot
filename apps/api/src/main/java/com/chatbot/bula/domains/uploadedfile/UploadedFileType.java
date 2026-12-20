package com.chatbot.bula.domains.uploadedfile;

import java.util.Optional;

public enum UploadedFileType {

    NOTICE,
    TERMS_OF_REFERENCE,
    NOTICE_WITH_TERMS;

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

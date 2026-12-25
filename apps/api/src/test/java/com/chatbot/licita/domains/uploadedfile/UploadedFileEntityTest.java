package com.chatbot.licita.domains.uploadedfile;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class UploadedFileEntityTest {

    @Test
    void newestIsTheOneWithTheLatestDateInTheDocument() {
        UploadedFileEntity retified = file(LocalDate.of(2026, 4, 2), "2026-03-01T10:00:00Z", "2026-01-01T10:00:00Z");
        UploadedFileEntity original = file(LocalDate.of(2026, 3, 20), "2026-03-30T10:00:00Z", "2026-02-01T10:00:00Z");

        assertThat(retified.isNewerThan(original)).isTrue();
        assertThat(original.isNewerThan(retified)).isFalse();
    }

    @Test
    void usesThePdfDateWhenTheDocumentDateIsMissingOrTheSame() {
        UploadedFileEntity withoutDate = file(null, "2026-04-02T10:00:00Z", "2026-01-01T10:00:00Z");
        UploadedFileEntity sameDate = file(LocalDate.of(2026, 3, 20), "2026-03-20T10:00:00Z", "2026-02-01T10:00:00Z");
        UploadedFileEntity original = file(LocalDate.of(2026, 3, 20), "2026-03-21T10:00:00Z", "2026-01-01T10:00:00Z");

        assertThat(withoutDate.isNewerThan(original)).isTrue();
        assertThat(original.isNewerThan(sameDate)).isTrue();
    }

    @Test
    void usesTheUploadOrderWhenNoDateTellsThemApart() {
        UploadedFileEntity sentLater = file(null, null, "2026-02-01T10:00:00Z");
        UploadedFileEntity sentBefore = file(LocalDate.of(2026, 3, 20), "2026-03-21T10:00:00Z", "2026-01-01T10:00:00Z");

        assertThat(sentLater.isNewerThan(sentBefore)).isTrue();
    }

    private UploadedFileEntity file(LocalDate publishedOn, String pdfCreatedAt, String uploadedAt) {
        UploadedFileEntity file = new UploadedFileEntity();
        file.setPublishedOn(publishedOn);
        file.setPdfCreatedAt(pdfCreatedAt == null ? null : Instant.parse(pdfCreatedAt));
        file.setUploadedAt(Instant.parse(uploadedAt));

        return file;
    }

}

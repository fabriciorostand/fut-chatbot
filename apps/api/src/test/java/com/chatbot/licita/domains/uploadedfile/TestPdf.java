package com.chatbot.licita.domains.uploadedfile;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Calendar;
import java.util.GregorianCalendar;

public class TestPdf {

    public static byte[] withPages(String... pages) throws IOException {
        return createdAt(null, pages);
    }

    public static byte[] createdAt(Instant creation, String... pages) throws IOException {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            document.getDocumentInformation().setCreationDate(calendarOf(creation));

            for (String text : pages) {
                addPage(document, text);
            }

            document.save(output);

            return output.toByteArray();
        }
    }

    private static Calendar calendarOf(Instant instant) {
        if (instant == null) {
            return null;
        }

        return GregorianCalendar.from(instant.atZone(ZoneOffset.UTC));
    }

    private static void addPage(PDDocument document, String text) throws IOException {
        PDPage page = new PDPage();
        document.addPage(page);

        try (PDPageContentStream stream = new PDPageContentStream(document, page)) {
            stream.beginText();
            stream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
            stream.setLeading(16);
            stream.newLineAtOffset(50, 700);

            for (String line : text.split("\n")) {
                stream.showText(line);
                stream.newLine();
            }

            stream.endText();
        }
    }

}

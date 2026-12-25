package com.chatbot.licita.domains.uploadedfile;

import com.chatbot.licita.exceptions.InvalidPdfException;
import com.chatbot.licita.exceptions.PdfWithoutTextException;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentInformation;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

@Component
public class PdfReader {

    public PdfDocument read(byte[] content) {
        PdfDocument document = load(content);

        if (document.pages().stream().allMatch(page -> page.content().isBlank())) {
            throw new PdfWithoutTextException("O PDF não tem texto selecionável");
        }

        return document;
    }

    private PdfDocument load(byte[] content) {
        try (PDDocument document = Loader.loadPDF(content)) {
            List<PdfPage> pages = new ArrayList<>();

            for (int number = 1; number <= document.getNumberOfPages(); number++) {
                pages.add(new PdfPage(number, textOf(document, number)));
            }

            return new PdfDocument(pages, createdAt(document.getDocumentInformation()));
        } catch (IOException exception) {
            throw new InvalidPdfException("O arquivo não pôde ser lido como PDF", exception);
        }
    }

    private Instant createdAt(PDDocumentInformation information) {
        Calendar date = information.getCreationDate() != null ? information.getCreationDate() : information.getModificationDate();

        return date == null ? null : date.toInstant();
    }

    private String textOf(PDDocument document, int pageNumber) throws IOException {
        PDFTextStripper stripper = new PDFTextStripper();
        stripper.setStartPage(pageNumber);
        stripper.setEndPage(pageNumber);
        stripper.setLineSeparator("\n");

        return stripper.getText(document).strip();
    }

}

package com.chatbot.bula.domains.uploadedfile;

import com.chatbot.bula.exceptions.InvalidPdfException;
import com.chatbot.bula.exceptions.PdfWithoutTextException;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@Component
public class PdfReader {

    public List<PdfPage> read(byte[] content) {
        List<PdfPage> pages = extractPages(content);

        if (pages.stream().allMatch(page -> page.content().isBlank())) {
            throw new PdfWithoutTextException("O PDF não tem texto selecionável");
        }

        return pages;
    }

    private List<PdfPage> extractPages(byte[] content) {
        try (PDDocument document = Loader.loadPDF(content)) {
            List<PdfPage> pages = new ArrayList<>();

            for (int number = 1; number <= document.getNumberOfPages(); number++) {
                pages.add(new PdfPage(number, textOf(document, number)));
            }

            return pages;
        } catch (IOException exception) {
            throw new InvalidPdfException("O arquivo não pôde ser lido como PDF", exception);
        }
    }

    private String textOf(PDDocument document, int pageNumber) throws IOException {
        PDFTextStripper stripper = new PDFTextStripper();
        stripper.setStartPage(pageNumber);
        stripper.setEndPage(pageNumber);
        stripper.setLineSeparator("\n");

        return stripper.getText(document).strip();
    }

}

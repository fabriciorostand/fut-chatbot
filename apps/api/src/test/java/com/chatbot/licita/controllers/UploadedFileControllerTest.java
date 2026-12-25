package com.chatbot.licita.controllers;

import com.chatbot.licita.domains.bidding.dtos.BiddingResponse;
import com.chatbot.licita.domains.uploadedfile.UploadedFileService;
import com.chatbot.licita.domains.uploadedfile.UploadedFileType;
import com.chatbot.licita.domains.uploadedfile.dtos.UploadedFileResponse;
import com.chatbot.licita.exceptions.FileIdentificationException;
import com.chatbot.licita.exceptions.GlobalHandler;
import com.chatbot.licita.exceptions.InvalidCostSheetException;
import com.chatbot.licita.exceptions.InvalidPdfException;
import com.chatbot.licita.exceptions.PdfWithoutTextException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class UploadedFileControllerTest {

    private final MockMultipartFile file = new MockMultipartFile("file", "edital.pdf", "application/pdf", new byte[]{1});

    private final UploadedFileService uploadedFileService = mock(UploadedFileService.class);

    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new UploadedFileController(uploadedFileService))
            .setControllerAdvice(new GlobalHandler())
            .build();

    @Test
    void returnsUploadedFile() throws Exception {
        when(uploadedFileService.upload(eq("edital.pdf"), any()))
                .thenReturn(new UploadedFileResponse(
                        UUID.randomUUID(), "edital.pdf", 3, List.of(2), UploadedFileType.NOTICE,
                        new BiddingResponse(UUID.randomUUID(), "Prefeitura de Linhares", "5", 2026)
                ));

        mockMvc.perform(multipart("/api/files").file(file))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pageCount").value(3))
                .andExpect(jsonPath("$.emptyPages[0]").value(2))
                .andExpect(jsonPath("$.type").value("NOTICE"))
                .andExpect(jsonPath("$.bidding.agencyName").value("Prefeitura de Linhares"))
                .andExpect(jsonPath("$.bidding.number").value("5"))
                .andExpect(jsonPath("$.bidding.year").value(2026));
    }

    @Test
    void reportsIdentificationFailure() throws Exception {
        when(uploadedFileService.upload(any(), any())).thenThrow(new FileIdentificationException("falhou", null));

        mockMvc.perform(multipart("/api/files").file(file))
                .andExpect(status().isBadGateway());
    }

    @Test
    void rejectsInvalidPdf() throws Exception {
        when(uploadedFileService.upload(any(), any())).thenThrow(new InvalidPdfException("inválido", null));

        mockMvc.perform(multipart("/api/files").file(file))
                .andExpect(status().isUnsupportedMediaType());
    }

    @Test
    void rejectsInvalidCostSheet() throws Exception {
        when(uploadedFileService.upload(any(), any())).thenThrow(new InvalidCostSheetException("inválida", null));

        mockMvc.perform(multipart("/api/files").file(file))
                .andExpect(status().isUnsupportedMediaType());
    }

    @Test
    void rejectsPdfWithoutText() throws Exception {
        when(uploadedFileService.upload(any(), any())).thenThrow(new PdfWithoutTextException("sem texto"));

        mockMvc.perform(multipart("/api/files").file(file))
                .andExpect(status().isUnprocessableContent());
    }

}

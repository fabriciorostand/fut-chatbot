package com.chatbot.licita.controllers;

import com.chatbot.licita.domains.uploadedfile.UploadedFileService;
import com.chatbot.licita.domains.uploadedfile.dtos.UploadedFileResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@RestController
@RequestMapping("/api/files")
@RequiredArgsConstructor
public class UploadedFileController {

    private final UploadedFileService uploadedFileService;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<UploadedFileResponse> upload(@RequestParam MultipartFile file) throws IOException {
        UploadedFileResponse uploadedFile = uploadedFileService.upload(file.getOriginalFilename(), file.getBytes());

        return ResponseEntity.ok(uploadedFile);
    }

}

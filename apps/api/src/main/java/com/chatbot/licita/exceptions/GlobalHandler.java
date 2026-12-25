package com.chatbot.licita.exceptions;

import jakarta.persistence.EntityNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalHandler {

    @ExceptionHandler(EntityNotFoundException.class)
    public ResponseEntity<Void> handleEntityNotFound() {
        return ResponseEntity
                .notFound()
                .build();
    }

    @ExceptionHandler(TitleGenerationException.class)
    public ResponseEntity<Void> handleTitleGeneration() {
        return ResponseEntity
                .status(HttpStatus.BAD_GATEWAY)
                .build();
    }

    @ExceptionHandler(FileIdentificationException.class)
    public ResponseEntity<Void> handleFileIdentification() {
        return ResponseEntity
                .status(HttpStatus.BAD_GATEWAY)
                .build();
    }

    @ExceptionHandler({InvalidPdfException.class, InvalidCostSheetException.class})
    public ResponseEntity<Void> handleInvalidFile() {
        return ResponseEntity
                .status(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
                .build();
    }

    @ExceptionHandler(PdfWithoutTextException.class)
    public ResponseEntity<Void> handlePdfWithoutText() {
        return ResponseEntity
                .unprocessableContent()
                .build();
    }

}

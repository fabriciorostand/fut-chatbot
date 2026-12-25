package com.chatbot.licita.exceptions;

public class PdfWithoutTextException extends RuntimeException {

    public PdfWithoutTextException(String message) {
        super(message);
    }

}

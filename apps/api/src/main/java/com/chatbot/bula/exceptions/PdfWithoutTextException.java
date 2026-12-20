package com.chatbot.bula.exceptions;

public class PdfWithoutTextException extends RuntimeException {

    public PdfWithoutTextException(String message) {
        super(message);
    }

}

package com.chatbot.licita.exceptions;

public class InPersonBiddingsUnavailableException extends RuntimeException {

    public InPersonBiddingsUnavailableException(Throwable cause) {
        super("PNCP did not list the in-person biddings", cause);
    }

}

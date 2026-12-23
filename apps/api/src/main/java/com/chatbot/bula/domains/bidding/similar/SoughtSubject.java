package com.chatbot.bula.domains.bidding.similar;

public record SoughtSubject(

        String subject

) {

    public SoughtSubject {
        subject = subject == null ? "" : subject;
    }

}

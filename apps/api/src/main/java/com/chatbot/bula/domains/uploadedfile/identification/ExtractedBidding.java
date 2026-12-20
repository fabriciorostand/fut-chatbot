package com.chatbot.bula.domains.uploadedfile.identification;

public record ExtractedBidding(

        String agencyName,
        String agencyCnpj,
        String modality,
        String number,
        String year,
        String processNumber,
        String object,
        String sessionAt

) {
}

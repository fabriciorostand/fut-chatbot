package com.chatbot.licita.domains.inconsistency;

import java.util.List;

public record ReadInconsistencies(

        List<ReadInconsistency> inconsistencies

) {

    public ReadInconsistencies {
        inconsistencies = inconsistencies == null ? List.of() : inconsistencies;
    }

    public record ReadInconsistency(String description,
                                    String proposalEffect,
                                    String file,
                                    int page,
                                    String excerpt,
                                    String otherFile,
                                    Integer otherPage,
                                    String otherExcerpt) {
    }

}

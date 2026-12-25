package com.chatbot.licita.domains.costsheet;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.math.BigDecimal;

@Embeddable
public record CostSheetTax(

        @Column(name = "name", nullable = false, length = 60)
        String name,

        @Column(name = "rate", nullable = false, precision = 12, scale = 10)
        BigDecimal rate

) {
}

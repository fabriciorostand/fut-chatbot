package com.chatbot.licita.domains.costsheet;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Embeddable
public record CostSheetItem(

        @Column(name = "description", nullable = false)
        String description,

        @Column(name = "quantity", nullable = false, precision = 19, scale = 6)
        BigDecimal quantity,

        @Column(name = "unit_value", nullable = false, precision = 19, scale = 6)
        BigDecimal unitValue,

        @Enumerated(EnumType.STRING)
        @Column(name = "recurrence", nullable = false, length = 10)
        CostRecurrence recurrence

) {

    public BigDecimal totalCost(int months) {
        BigDecimal cost = quantity.multiply(unitValue).setScale(2, RoundingMode.HALF_UP);

        return recurrence == CostRecurrence.MONTHLY ? cost.multiply(BigDecimal.valueOf(months)) : cost;
    }

}

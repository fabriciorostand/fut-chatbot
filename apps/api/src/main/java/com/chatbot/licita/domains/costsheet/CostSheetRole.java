package com.chatbot.licita.domains.costsheet;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Embeddable
public record CostSheetRole(

        @Column(name = "name", nullable = false)
        String name,

        @Column(name = "quantity", nullable = false)
        int quantity,

        @Column(name = "weekly_hours", nullable = false)
        int weeklyHours,

        @Column(name = "salary", nullable = false, precision = 19, scale = 6)
        BigDecimal salary,

        @Column(name = "allowances", nullable = false, precision = 19, scale = 6)
        BigDecimal allowances,

        @Column(name = "charges_rate", nullable = false, precision = 12, scale = 10)
        BigDecimal chargesRate,

        @Column(name = "benefits", nullable = false, precision = 19, scale = 6)
        BigDecimal benefits,

        @Column(name = "severance_rate", nullable = false, precision = 12, scale = 10)
        BigDecimal severanceRate,

        @Column(name = "replacement_rate", nullable = false, precision = 12, scale = 10)
        BigDecimal replacementRate

) {

    public BigDecimal monthlyCost() {
        BigDecimal rates = chargesRate.add(severanceRate).add(replacementRate);

        return salary.add(allowances)
                .multiply(BigDecimal.ONE.add(rates))
                .add(benefits)
                .setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal totalCost(int months) {
        return monthlyCost()
                .multiply(BigDecimal.valueOf(quantity))
                .multiply(BigDecimal.valueOf(months));
    }

    public CostSheetRole withQuantity(int newQuantity) {
        return new CostSheetRole(name, newQuantity, weeklyHours, salary, allowances, chargesRate, benefits, severanceRate, replacementRate);
    }

}

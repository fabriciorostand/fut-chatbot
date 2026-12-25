package com.chatbot.licita.domains.collectiveagreement;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "collective_agreement_floors")
@Getter
@Setter
public class FloorEntity {

    @Id
    private UUID id;

    @Column(name = "role", nullable = false, length = 150)
    private String role;

    @Column(name = "monthly_salary", nullable = false, precision = 15, scale = 2)
    private BigDecimal monthlySalary;

    @Column(name = "weekly_hours", nullable = false)
    private Integer weeklyHours;

    @Column(name = "effective_from", nullable = false)
    private LocalDate effectiveFrom;

    public BigDecimal salaryFor(int hours) {
        return monthlySalary.multiply(BigDecimal.valueOf(hours))
                .divide(BigDecimal.valueOf(weeklyHours), 2, RoundingMode.HALF_UP);
    }

}

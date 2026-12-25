package com.chatbot.licita.domains.company;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "company_profile")
@Getter
@Setter
public class CompanyProfileEntity {

    @Id
    private UUID id;

    @Column(name = "legal_name", nullable = false)
    private String legalName;

    @Column(name = "cnpj", nullable = false, length = 14)
    private String cnpj;

    @Column(name = "city", nullable = false, length = 100)
    private String city;

    @Column(name = "state", nullable = false, length = 2)
    private String state;

    @Column(name = "employees", nullable = false)
    private Integer employees;

    @Column(name = "annual_revenue", nullable = false, precision = 15, scale = 2)
    private BigDecimal annualRevenue;

    @Column(name = "tax_regime", nullable = false, length = 60)
    private String taxRegime;

    @Column(name = "small_business", nullable = false)
    private Boolean smallBusiness;

    @Column(name = "balance_year", nullable = false)
    private Integer balanceYear;

    @Column(name = "general_liquidity", nullable = false, precision = 5, scale = 2)
    private BigDecimal generalLiquidity;

    @Column(name = "solvency", nullable = false, precision = 5, scale = 2)
    private BigDecimal solvency;

    @Column(name = "current_liquidity", nullable = false, precision = 5, scale = 2)
    private BigDecimal currentLiquidity;

    @Column(name = "equity", nullable = false, precision = 15, scale = 2)
    private BigDecimal equity;

    @Column(name = "staffing_minimum_profit", nullable = false, precision = 5, scale = 4)
    private BigDecimal staffingMinimumProfit;

    @Column(name = "software_minimum_profit", nullable = false, precision = 5, scale = 4)
    private BigDecimal softwareMinimumProfit;

}

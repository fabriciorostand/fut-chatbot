package com.chatbot.licita.domains.company;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Entity
@Table(name = "company_attestations")
@Getter
@Setter
public class AttestationEntity {

    @Id
    private UUID id;

    @Column(name = "client_name", nullable = false)
    private String clientName;

    @Column(name = "service", nullable = false, columnDefinition = "TEXT")
    private String service;

    @Column(name = "quantity", nullable = false)
    private Integer quantity;

    @Column(name = "unit", nullable = false, length = 60)
    private String unit;

    @Column(name = "months", nullable = false)
    private Integer months;

}

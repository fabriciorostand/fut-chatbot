package com.chatbot.licita.domains.company;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Entity
@Table(name = "company_cnaes")
@Getter
@Setter
public class CnaeEntity {

    @Id
    private UUID id;

    @Column(name = "code", nullable = false, length = 9)
    private String code;

    @Column(name = "description", nullable = false)
    private String description;

    @Column(name = "main", nullable = false)
    private Boolean main;

}

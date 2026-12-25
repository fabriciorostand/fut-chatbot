package com.chatbot.licita.domains.company;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "company_certificates")
@Getter
@Setter
public class CertificateEntity {

    @Id
    private UUID id;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Column(name = "issuer", nullable = false, length = 150)
    private String issuer;

    @Column(name = "expires_on", nullable = false)
    private LocalDate expiresOn;

}

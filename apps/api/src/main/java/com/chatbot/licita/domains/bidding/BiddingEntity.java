package com.chatbot.licita.domains.bidding;

import jakarta.persistence.*;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "biddings")
@Getter
@Setter
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class BiddingEntity {

    @Id
    @UuidGenerator
    @EqualsAndHashCode.Include
    private UUID id;

    @Column(name = "agency_name", nullable = false)
    private String agencyName;

    @Column(name = "agency_cnpj", length = 14)
    private String agencyCnpj;

    @Column(name = "modality", length = 60)
    private String modality;

    @Column(name = "number", length = 20)
    private String number;

    @Column(name = "year")
    private Integer year;

    @Column(name = "process_number", length = 50)
    private String processNumber;

    @Column(name = "object", columnDefinition = "TEXT")
    private String object;

    @Column(name = "estimated_value", precision = 15, scale = 2)
    private BigDecimal estimatedValue;

    @Column(name = "session_at")
    private Instant sessionAt;

    @Column(name = "pncp_number", length = 40)
    private String pncpNumber;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public String label() {
        String label = modality == null ? "Certame" : modality;
        String identifier = number == null ? "processo " + processNumber : number + "/" + year;

        return label + " " + identifier + " - " + agencyName;
    }

    public String description() {
        return object == null ? label() : label() + " - " + object;
    }

}

package com.chatbot.licita.domains.collectiveagreement;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "collective_agreements")
@Getter
@Setter
public class CollectiveAgreementEntity {

    @Id
    private UUID id;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "state", nullable = false, length = 2)
    private String state;

    @Column(name = "registration", nullable = false, length = 30)
    private String registration;

    @Column(name = "starts_on", nullable = false)
    private LocalDate startsOn;

    @Column(name = "ends_on", nullable = false)
    private LocalDate endsOn;

    @OneToMany
    @JoinColumn(name = "collective_agreement_id")
    @OrderBy("effectiveFrom, role")
    private List<FloorEntity> floors = new ArrayList<>();

    @OneToMany
    @JoinColumn(name = "collective_agreement_id")
    @OrderBy("effectiveFrom, name")
    private List<BenefitEntity> benefits = new ArrayList<>();

}

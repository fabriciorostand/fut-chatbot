package com.chatbot.licita.domains.clause;

import com.chatbot.licita.domains.uploadedfile.UploadedFileEntity;
import com.chatbot.licita.domains.uploadedfile.chunk.PageReference;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.UuidGenerator;
import org.springframework.ai.document.Document;

import java.util.UUID;

@Entity
@Table(name = "bidding_clauses")
@Getter
@Setter
public class ClauseEntity {

    @Id
    @UuidGenerator
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "uploaded_file_id", nullable = false)
    private UploadedFileEntity uploadedFile;

    @Enumerated(EnumType.STRING)
    @Column(name = "topic", nullable = false, length = 30)
    private ClauseTopic topic;

    @Column(name = "description", nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(name = "page", nullable = false)
    private int page;

    @Column(name = "position", nullable = false)
    private int position;

    @Enumerated(EnumType.STRING)
    @Column(name = "risk_level", length = 20)
    private RiskLevel riskLevel;

    @Column(name = "risk_reason", columnDefinition = "TEXT")
    private String riskReason;

    @Column(name = "legal_basis", columnDefinition = "TEXT")
    private String legalBasis;

    public Document document() {
        return Document.builder()
                .text(topic.getLabel() + ": " + description)
                .metadata(reference().toMetadata())
                .build();
    }

    public String describe() {
        String basis = riskLevel == RiskLevel.ILLEGAL_SIGN ? " Fundamento: " + legalBasis + "." : "";

        return "- " + topic.getLabel() + " (" + reference().citation() + "): "
                + description + " Motivo: " + riskReason
                + basis;
    }

    public PageReference reference() {
        return new PageReference(uploadedFile.getName(), uploadedFile.label(), page);
    }

}

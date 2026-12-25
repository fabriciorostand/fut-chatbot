package com.chatbot.licita.domains.requirement;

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
@Table(name = "bidding_team_roles")
@Getter
@Setter
public class TeamRoleEntity {

    @Id
    @UuidGenerator
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "uploaded_file_id", nullable = false)
    private UploadedFileEntity uploadedFile;

    @Column(name = "role", nullable = false, length = 200)
    private String role;

    @Column(name = "quantity", length = 200)
    private String quantity;

    @Column(name = "qualifications", nullable = false, columnDefinition = "TEXT")
    private String qualifications;

    @Enumerated(EnumType.STRING)
    @Column(name = "proof_moment", nullable = false, length = 20)
    private ProofMoment proofMoment;

    @Column(name = "page", nullable = false)
    private int page;

    @Column(name = "position", nullable = false)
    private int position;

    public String describe() {
        return "## " + role + " (" + reference().citation() + ")\n"
                + "- Quantidade: " + (quantity == null ? "não fixada" : quantity) + "\n"
                + "- Qualificações: " + qualifications + "\n"
                + "- Quando comprovar: " + proofMoment.getLabel();
    }

    public PageReference reference() {
        return new PageReference(uploadedFile.getName(), uploadedFile.label(), page);
    }

    public Document document() {
        return Document.builder()
                .text(role + ": " + qualifications)
                .metadata(reference().toMetadata())
                .build();
    }

}

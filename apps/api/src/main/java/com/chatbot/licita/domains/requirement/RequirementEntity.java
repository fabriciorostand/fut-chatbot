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
@Table(name = "bidding_requirements")
@Getter
@Setter
public class RequirementEntity {

    @Id
    @UuidGenerator
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "uploaded_file_id", nullable = false)
    private UploadedFileEntity uploadedFile;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 40)
    private RequirementCategory category;

    @Column(name = "description", nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(name = "page", nullable = false)
    private int page;

    @Column(name = "position", nullable = false)
    private int position;

    public PageReference reference() {
        return new PageReference(uploadedFile.getName(), uploadedFile.label(), page);
    }

    public Document document() {
        return Document.builder()
                .text(description)
                .metadata(reference().toMetadata())
                .build();
    }

}

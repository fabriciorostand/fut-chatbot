package com.chatbot.licita.domains.inconsistency;

import com.chatbot.licita.domains.uploadedfile.UploadedFileEntity;
import com.chatbot.licita.domains.uploadedfile.chunk.PageReference;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.UuidGenerator;
import org.springframework.ai.document.Document;

import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

@Entity
@Table(name = "bidding_inconsistencies")
@Getter
@Setter
public class InconsistencyEntity {

    @Id
    @UuidGenerator
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "uploaded_file_id", nullable = false)
    private UploadedFileEntity uploadedFile;

    @Column(name = "page", nullable = false)
    private int page;

    @Column(name = "excerpt", nullable = false, columnDefinition = "TEXT")
    private String excerpt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "other_uploaded_file_id")
    private UploadedFileEntity otherUploadedFile;

    @Column(name = "other_page")
    private Integer otherPage;

    @Column(name = "other_excerpt", columnDefinition = "TEXT")
    private String otherExcerpt;

    @Column(name = "description", nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(name = "proposal_effect", nullable = false, columnDefinition = "TEXT")
    private String proposalEffect;

    @Column(name = "position", nullable = false)
    private int position;

    public List<Document> documents() {
        Stream<Document> first = Stream.of(documentOf(excerpt, reference()));
        Stream<Document> other = hasOtherSide() ? Stream.of(documentOf(otherExcerpt, otherReference())) : Stream.empty();

        return Stream.concat(first, other)
                .toList();
    }

    public String describe() {
        String otherSide = hasOtherSide() ? "\n- Outro trecho (" + otherReference().citation() + "): " + otherExcerpt : "";

        return "## " + description + "\n"
                + "- Trecho (" + reference().citation() + "): " + excerpt
                + otherSide + "\n"
                + "- Efeito na proposta: " + proposalEffect;
    }

    private Document documentOf(String text, PageReference reference) {
        return Document.builder()
                .text(text)
                .metadata(reference.toMetadata())
                .build();
    }

    public PageReference reference() {
        return new PageReference(uploadedFile.getName(), uploadedFile.label(), page);
    }

    public boolean hasOtherSide() {
        return otherUploadedFile != null;
    }

    public PageReference otherReference() {
        return new PageReference(otherUploadedFile.getName(), otherUploadedFile.label(), otherPage);
    }

}

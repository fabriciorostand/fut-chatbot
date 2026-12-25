package com.chatbot.licita.domains.uploadedfile;

import com.chatbot.licita.domains.bidding.BiddingEntity;
import com.chatbot.licita.domains.uploadedfile.chunk.PageReference;
import jakarta.persistence.*;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Entity
@Table(name = "uploaded_files")
@Getter
@Setter
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class UploadedFileEntity {

    @Id
    @UuidGenerator
    @EqualsAndHashCode.Include
    private UUID id;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "content_hash", nullable = false, length = 64, unique = true)
    private String contentHash;

    @CreationTimestamp
    @Column(name = "uploaded_at", nullable = false, updatable = false)
    private Instant uploadedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", length = 30)
    private UploadedFileType type;

    @Column(name = "terms_start_page")
    private Integer termsStartPage;

    @Column(name = "published_on")
    private LocalDate publishedOn;

    @Column(name = "pdf_created_at")
    private Instant pdfCreatedAt;

    @Column(name = "requirements_read_at")
    private Instant requirementsReadAt;

    @Column(name = "clauses_read_at")
    private Instant clausesReadAt;

    @Column(name = "governing_law", length = 30)
    private String governingLaw;

    @Column(name = "inconsistencies_read_at")
    private Instant inconsistenciesReadAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "bidding_id")
    private BiddingEntity bidding;

    @OneToMany(mappedBy = "uploadedFile", cascade = CascadeType.PERSIST)
    @OrderBy("pageNumber")
    private List<UploadedFilePageEntity> pages = new ArrayList<>();

    public boolean isNoticeOfBidding() {
        return type != null && type.hasNotice() && bidding != null;
    }

    public boolean isTermsWithoutBidding() {
        return type == UploadedFileType.TERMS_OF_REFERENCE && bidding == null;
    }

    public boolean isCostSheet() {
        return type == UploadedFileType.COST_SHEET;
    }

    public String label() {
        return UploadedFileType.labelOf(type);
    }

    public boolean hasReadRequirements() {
        return requirementsReadAt != null;
    }

    public boolean hasReadClauses() {
        return clausesReadAt != null;
    }

    public boolean hasReadInconsistencies() {
        return inconsistenciesReadAt != null;
    }

    public String labeledText() {
        return pages.stream()
                .map(page -> "[" + new PageReference(name, label(), page.getPageNumber()).citation() + "]\n" + page.getContent())
                .collect(Collectors.joining("\n\n"));
    }

    public String biddingGroup() {
        return bidding == null ? id.toString() : bidding.getId().toString();
    }

    public String versionGroup() {
        if (bidding == null) {
            return id.toString();
        }

        return bidding.getId() + "-" + type.hasNotice();
    }

    public boolean isNewerThan(UploadedFileEntity other) {
        if (differ(publishedOn, other.publishedOn)) {
            return publishedOn.isAfter(other.publishedOn);
        }

        if (differ(pdfCreatedAt, other.pdfCreatedAt)) {
            return pdfCreatedAt.isAfter(other.pdfCreatedAt);
        }

        return uploadedAt.isAfter(other.uploadedAt);
    }

    private boolean differ(Object date, Object otherDate) {
        return date != null && otherDate != null && !date.equals(otherDate);
    }

}

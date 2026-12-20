package com.chatbot.bula.domains.uploadedfile;

import com.chatbot.bula.domains.bidding.BiddingEntity;
import jakarta.persistence.*;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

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

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "bidding_id")
    private BiddingEntity bidding;

    @OneToMany(mappedBy = "uploadedFile", cascade = CascadeType.PERSIST)
    @OrderBy("pageNumber")
    private List<UploadedFilePageEntity> pages = new ArrayList<>();

}

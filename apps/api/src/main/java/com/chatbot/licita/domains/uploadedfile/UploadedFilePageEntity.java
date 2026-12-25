package com.chatbot.licita.domains.uploadedfile;

import jakarta.persistence.*;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.UuidGenerator;

import java.util.UUID;

@Entity
@Table(name = "uploaded_file_pages")
@Getter
@Setter
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class UploadedFilePageEntity {

    @Id
    @UuidGenerator
    @EqualsAndHashCode.Include
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "uploaded_file_id", nullable = false)
    private UploadedFileEntity uploadedFile;

    @Column(name = "page_number", nullable = false)
    private int pageNumber;

    @Column(name = "content", nullable = false, columnDefinition = "TEXT")
    private String content;

}

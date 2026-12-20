package com.chatbot.bula.domains.uploadedfile;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface UploadedFileRepository extends JpaRepository<UploadedFileEntity, UUID> {

    Optional<UploadedFileEntity> findByContentHash(String contentHash);

}

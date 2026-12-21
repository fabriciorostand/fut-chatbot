package com.chatbot.bula.domains.uploadedfile;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UploadedFileRepository extends JpaRepository<UploadedFileEntity, UUID> {

    Optional<UploadedFileEntity> findByContentHash(String contentHash);

    @Query("""
            SELECT DISTINCT f
            FROM MessageEntity m
            JOIN m.files f
            WHERE m.chat.id = :chatId
            """)
    List<UploadedFileEntity> findAllByChatId(UUID chatId);

    @Query("""
            SELECT COUNT(f) > 0
            FROM MessageEntity m
            JOIN m.files f
            WHERE m.chat.id = :chatId
            """)
    boolean existsByChatId(UUID chatId);

}

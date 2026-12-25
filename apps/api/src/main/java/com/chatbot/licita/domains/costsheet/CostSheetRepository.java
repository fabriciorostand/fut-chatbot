package com.chatbot.licita.domains.costsheet;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CostSheetRepository extends JpaRepository<CostSheetEntity, UUID> {

    Optional<CostSheetEntity> findByUploadedFileId(UUID uploadedFileId);

    @Query("""
            SELECT c
            FROM MessageEntity m
            JOIN m.files f
            JOIN CostSheetEntity c ON c.uploadedFile = f
            WHERE m.chat.id = :chatId
            GROUP BY c, f.uploadedAt
            ORDER BY MAX(m.sentAt), f.uploadedAt
            """)
    List<CostSheetEntity> findAllByChatIdOrderByLastSent(UUID chatId);

}

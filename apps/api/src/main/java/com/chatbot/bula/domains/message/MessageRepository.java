package com.chatbot.bula.domains.message;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MessageRepository extends JpaRepository<MessageEntity, UUID> {
    List<MessageEntity> findAllByChatIdOrderBySentAtAsc(UUID chatId);
    Page<MessageEntity> findAllByChatId(UUID chatId, Pageable pageable);
    Optional<MessageEntity> findFirstByChatIdAndSenderOrderBySentAtDesc(UUID chatId, MessageSender sender);
    List<MessageEntity> findTop2ByChatIdOrderBySentAtDesc(UUID chatId);

    @Query("""
            SELECT b.id
            FROM MessageEntity m
            JOIN m.biddings b
            WHERE m.id = :messageId
            """)
    List<UUID> findBiddingIdsByMessageId(UUID messageId);
}

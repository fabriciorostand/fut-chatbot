package com.chatbot.licita.domains.message;

import com.chatbot.licita.domains.bidding.BiddingEntity;
import com.chatbot.licita.domains.chat.ChatEntity;
import com.chatbot.licita.domains.uploadedfile.UploadedFileEntity;
import jakarta.persistence.*;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "messages")
@Getter
@Setter
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class MessageEntity {

    @Id
    @UuidGenerator
    @EqualsAndHashCode.Include
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "chat_id", nullable = false)
    private ChatEntity chat;

    @Enumerated(EnumType.STRING)
    @Column(name = "sender", nullable = false, length = 15)
    private MessageSender sender;

    @Column(name = "content", nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(name = "sent_at")
    private Instant sentAt;

    @ManyToMany
    @JoinTable(
            name = "message_files",
            joinColumns = @JoinColumn(name = "message_id"),
            inverseJoinColumns = @JoinColumn(name = "uploaded_file_id")
    )
    @OrderBy("name")
    @BatchSize(size = 100)
    private List<UploadedFileEntity> files = new ArrayList<>();

    @ManyToMany
    @JoinTable(
            name = "message_biddings",
            joinColumns = @JoinColumn(name = "message_id"),
            inverseJoinColumns = @JoinColumn(name = "bidding_id")
    )
    private List<BiddingEntity> biddings = new ArrayList<>();

}

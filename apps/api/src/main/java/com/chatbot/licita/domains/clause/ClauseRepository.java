package com.chatbot.licita.domains.clause;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface ClauseRepository extends JpaRepository<ClauseEntity, UUID> {

    @EntityGraph(attributePaths = "uploadedFile")
    List<ClauseEntity> findAllByUploadedFileIdInOrderByPosition(Collection<UUID> uploadedFileIds);

    void deleteAllByUploadedFileIdIn(Collection<UUID> uploadedFileIds);

}

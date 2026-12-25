package com.chatbot.licita.domains.requirement;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface RequirementRepository extends JpaRepository<RequirementEntity, UUID> {

    @EntityGraph(attributePaths = "uploadedFile")
    List<RequirementEntity> findAllByUploadedFileIdInOrderByPosition(Collection<UUID> uploadedFileIds);

    void deleteAllByUploadedFileIdIn(Collection<UUID> uploadedFileIds);

}

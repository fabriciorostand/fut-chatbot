package com.chatbot.licita.domains.inconsistency;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface InconsistencyRepository extends JpaRepository<InconsistencyEntity, UUID> {

    @EntityGraph(attributePaths = {"uploadedFile", "otherUploadedFile"})
    List<InconsistencyEntity> findAllByUploadedFileIdInOrderByPosition(Collection<UUID> uploadedFileIds);

    void deleteAllByUploadedFileIdIn(Collection<UUID> uploadedFileIds);

}

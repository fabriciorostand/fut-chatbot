package com.chatbot.licita.domains.collectiveagreement;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface CollectiveAgreementRepository extends JpaRepository<CollectiveAgreementEntity, UUID> {

    Optional<CollectiveAgreementEntity> findFirstByOrderByStartsOnDesc();

}

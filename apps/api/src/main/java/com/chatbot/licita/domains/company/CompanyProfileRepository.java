package com.chatbot.licita.domains.company;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface CompanyProfileRepository extends JpaRepository<CompanyProfileEntity, UUID> {

    Optional<CompanyProfileEntity> findFirstBy();

}

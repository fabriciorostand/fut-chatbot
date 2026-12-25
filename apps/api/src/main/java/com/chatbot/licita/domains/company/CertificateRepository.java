package com.chatbot.licita.domains.company;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface CertificateRepository extends JpaRepository<CertificateEntity, UUID> {

    List<CertificateEntity> findAllByOrderByExpiresOnAsc();

}

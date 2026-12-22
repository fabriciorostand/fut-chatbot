package com.chatbot.bula.domains.company;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface CnaeRepository extends JpaRepository<CnaeEntity, UUID> {

    List<CnaeEntity> findAllByOrderByMainDescCodeAsc();

}

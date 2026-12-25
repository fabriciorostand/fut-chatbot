package com.chatbot.licita.domains.biddingresult;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface BiddingResultRepository extends JpaRepository<BiddingResultEntity, UUID> {

    List<BiddingResultEntity> findAllByBiddingIdOrderByItemNumber(UUID biddingId);

}

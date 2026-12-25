package com.chatbot.licita.domains.bidding;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BiddingRepository extends JpaRepository<BiddingEntity, UUID> {

    Optional<BiddingEntity> findFirstByPncpNumberOrderByCreatedAt(String pncpNumber);

    @Modifying
    @Query(value = "LOCK TABLE biddings IN SHARE ROW EXCLUSIVE MODE", nativeQuery = true)
    void waitForOtherRegistrations();

    @Query("""
            SELECT b
            FROM BiddingEntity b
            WHERE (b.number = :number AND b.year = :year)
               OR b.processNumber = :processNumber
            ORDER BY b.createdAt
            """)
    List<BiddingEntity> findByNumberOrProcess(String number, Integer year, String processNumber);

    @Modifying
    @Query(value = "UPDATE biddings SET object_embedding = CAST(:embedding AS VECTOR) WHERE id = :id", nativeQuery = true)
    void saveObjectEmbedding(UUID id, String embedding);

    @Query(value = """
            SELECT *
            FROM biddings
            WHERE object_embedding IS NOT NULL
              AND id <> ALL (:excludedIds)
            ORDER BY object_embedding <=> CAST(:embedding AS VECTOR)
            LIMIT :limit
            """, nativeQuery = true)
    List<BiddingEntity> findClosest(String embedding, UUID[] excludedIds, int limit);

}

package com.tattle.transaction;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

public interface TransactionRepository extends MongoRepository<Transaction, String> {

    Optional<Transaction> findByEventId(String eventId);

    @Query(value = "{ cardId: ?0, occurredAt: { $gte: ?1, $lte: ?2 } }", sort = "{ occurredAt: -1 }")
    List<Transaction> findForCardBetween(String cardId, Instant from, Instant to);

    List<Transaction> findTop25ByOrderByOccurredAtDesc();

    boolean existsByOccurredAtAfter(Instant moment);
}

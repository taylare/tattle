package com.tattle.config;

import com.tattle.alert.Alert;
import com.tattle.transaction.Transaction;
import jakarta.annotation.PostConstruct;
import org.springframework.data.domain.Sort.Direction;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.stereotype.Component;

/** Creates the indexes at startup. Asking for one that already exists does nothing. */
@Component
public class MongoIndexes {

    private final MongoTemplate mongo;
    private final TattleProperties.Retention retention;

    MongoIndexes(MongoTemplate mongo, TattleProperties properties) {
        this.mongo = mongo;
        this.retention = properties.retention();
    }

    @PostConstruct
    void create() {
        var transactions = mongo.indexOps(Transaction.class);
        // Matches the scoring query exactly: one card, newest first
        transactions.createIndex(new Index("cardId", Direction.ASC).on("occurredAt", Direction.DESC));
        // The database refuses a repeated event even if two copies arrive at the same moment
        transactions.createIndex(new Index("eventId", Direction.ASC).unique());
        transactions.createIndex(new Index("occurredAt", Direction.DESC).expire(retention.transactions()));

        mongo.indexOps(Alert.class)
                .createIndex(new Index("createdAt", Direction.DESC).expire(retention.alerts()));
    }
}

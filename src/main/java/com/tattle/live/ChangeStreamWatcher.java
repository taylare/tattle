package com.tattle.live;

import com.mongodb.MongoCommandException;
import com.mongodb.MongoException;
import com.mongodb.client.ChangeStreamIterable;
import com.mongodb.client.MongoChangeStreamCursor;
import com.mongodb.client.model.Aggregates;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.changestream.ChangeStreamDocument;
import com.tattle.alert.Alert;
import com.tattle.transaction.Transaction;
import jakarta.annotation.PreDestroy;
import java.time.Duration;
import java.util.List;
import org.bson.BsonDocument;
import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Component;

/**
 * Listens to MongoDB for new documents and passes them to the live feed.
 *
 * <p>Following the database, rather than broadcasting from the scoring code, means the dashboard can
 * only ever show things that were really saved. It would also keep working with several copies of the app.
 */
@Component
class ChangeStreamWatcher {

    private static final Logger log = LoggerFactory.getLogger(ChangeStreamWatcher.class);
    private static final Duration RETRY_DELAY = Duration.ofSeconds(5);

    private final MongoTemplate mongo;
    private final LiveFeed liveFeed;
    private volatile boolean running = true;

    ChangeStreamWatcher(MongoTemplate mongo, LiveFeed liveFeed) {
        this.mongo = mongo;
        this.liveFeed = liveFeed;
    }

    @EventListener(ApplicationReadyEvent.class)
    void start() {
        // Watching is almost all waiting, which is exactly what virtual threads make cheap
        Thread.ofVirtual().name("watch-transactions").start(() -> watch(Transaction.class, "transaction"));
        Thread.ofVirtual().name("watch-alerts").start(() -> watch(Alert.class, "alert"));
    }

    @PreDestroy
    void stop() {
        running = false;
    }

    private <T> void watch(Class<T> type, String eventName) {
        BsonDocument lastSeenToken = null;
        while (running) {
            try (MongoChangeStreamCursor<ChangeStreamDocument<Document>> changes = open(type, lastSeenToken)) {
                while (running) {
                    ChangeStreamDocument<Document> change = changes.next();
                    lastSeenToken = change.getResumeToken();
                    liveFeed.broadcast(eventName, mongo.getConverter().read(type, change.getFullDocument()));
                }
            } catch (MongoException | IllegalStateException problem) {
                if (!running) {
                    return;
                }
                // The server itself refused, most likely because the token is too old. Start from now instead
                if (problem instanceof MongoCommandException) {
                    lastSeenToken = null;
                }
                log.warn("Lost the {} change stream, retrying: {}", eventName, problem.getMessage());
                pause();
            }
        }
    }

    private MongoChangeStreamCursor<ChangeStreamDocument<Document>> open(Class<?> type, BsonDocument resumeToken) {
        ChangeStreamIterable<Document> stream = mongo.getCollection(mongo.getCollectionName(type))
                .watch(List.of(Aggregates.match(Filters.eq("operationType", "insert"))));
        // Resuming from the last token means nothing is missed while the connection was down
        return resumeToken == null ? stream.cursor() : stream.resumeAfter(resumeToken).cursor();
    }

    private void pause() {
        try {
            Thread.sleep(RETRY_DELAY);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            running = false;
        }
    }
}

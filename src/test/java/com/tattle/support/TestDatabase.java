package com.tattle.support;

import de.bwaldvogel.mongo.MongoServer;
import de.bwaldvogel.mongo.backend.memory.MemoryBackend;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;

/**
 * Starts an in-memory stand-in for MongoDB, so tests need nothing installed.
 *
 * <p>Set TATTLE_TEST_MONGODB_URI to run the same tests against a real MongoDB, which CI does.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestDatabase {

    /** Starts the server on a free port. */
    public static MongoServer startServer() {
        MongoServer server = new MongoServer(new MemoryBackend());
        // Change streams read from the oplog, which is off by default
        server.enableOplog();
        server.bind();
        return server;
    }

    public static String addressOf(MongoServer server) {
        return server.getConnectionString() + "/tattle";
    }

    @Bean(destroyMethod = "shutdownNow")
    MongoServer mongoServer() {
        return startServer();
    }

    @Bean
    DynamicPropertyRegistrar databaseAddress(MongoServer server) {
        String realDatabase = System.getenv("TATTLE_TEST_MONGODB_URI");
        String address = realDatabase != null ? realDatabase : addressOf(server);
        return registry -> registry.add("spring.mongodb.uri", () -> address);
    }
}

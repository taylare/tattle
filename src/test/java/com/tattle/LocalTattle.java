package com.tattle;

import com.tattle.support.TestDatabase;

/** Runs the whole app with an in-memory database: mvn spring-boot:test-run */
class LocalTattle {

    public static void main(String[] args) {
        // Everything is forgotten when the app stops, which suits trying things out
        System.setProperty("spring.mongodb.uri", TestDatabase.addressOf(TestDatabase.startServer()));
        TattleApplication.main(args);
    }
}

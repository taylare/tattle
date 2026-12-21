package com.tattle.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Every threshold lives in application.yml, so the rules can be tuned without touching the code. */
@ConfigurationProperties("tattle")
public record TattleProperties(
        int alertThreshold,
        Rules rules,
        Retention retention,
        Simulation simulation,
        Live live) {

    public record Rules(
            ImpossibleTravel impossibleTravel,
            SpendingSpike spendingSpike,
            RapidRepeats rapidRepeats) {
    }

    public record ImpossibleTravel(int points, double maxSpeedKmh, double minDistanceKm) {
    }

    public record SpendingSpike(int points, double timesUsual, double deviations, int minHistory) {
    }

    public record RapidRepeats(int points, int purchases, Duration window) {
    }

    public record Retention(Duration transactions, Duration alerts) {
    }

    public record Simulation(boolean enabled, Duration interval, int scenarioEvery, Duration scenarioCooldown) {
    }

    public record Live(int maxViewers, Duration heartbeat) {
    }
}

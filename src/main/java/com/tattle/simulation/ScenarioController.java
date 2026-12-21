package com.tattle.simulation;

import com.tattle.config.TattleProperties;
import com.tattle.transaction.Transaction;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
class ScenarioController {

    private final ScenarioPlayer scenarioPlayer;
    private final Clock clock;
    private final Duration cooldown;

    private Instant nextAllowed = Instant.MIN;

    ScenarioController(ScenarioPlayer scenarioPlayer, Clock clock, TattleProperties properties) {
        this.scenarioPlayer = scenarioPlayer;
        this.clock = clock;
        this.cooldown = properties.simulation().scenarioCooldown();
    }

    @PostMapping("/api/scenarios/{scenario}")
    Transaction play(@PathVariable Scenario scenario) {
        waitYourTurn();
        return scenarioPlayer.play(scenario);
    }

    /** The demo is public, so one shared pause stops a held-down button from flooding the database. */
    private synchronized void waitYourTurn() {
        Instant now = clock.instant();
        if (now.isBefore(nextAllowed)) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "Tattle is still dealing with the last one. Try again in a few seconds.");
        }
        nextAllowed = now.plus(cooldown);
    }
}

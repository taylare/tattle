package com.tattle.simulation;

import com.tattle.config.TattleProperties;
import com.tattle.live.LiveFeed;
import com.tattle.scoring.ScoringService;
import com.tattle.transaction.TransactionRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Keeps the dashboard lively, but only while somebody is looking at it. */
@Component
class Simulator {

    private static final Logger log = LoggerFactory.getLogger(Simulator.class);
    private static final int WARM_UP_PURCHASES = 18;

    private final LiveFeed liveFeed;
    private final CardDeck deck;
    private final TransactionFactory factory;
    private final ScoringService scoring;
    private final ScenarioPlayer scenarioPlayer;
    private final TransactionRepository transactions;
    private final Clock clock;
    private final TattleProperties.Simulation settings;

    private int ticks;

    Simulator(LiveFeed liveFeed, CardDeck deck, TransactionFactory factory, ScoringService scoring,
            ScenarioPlayer scenarioPlayer, TransactionRepository transactions, Clock clock,
            TattleProperties properties) {
        this.liveFeed = liveFeed;
        this.deck = deck;
        this.factory = factory;
        this.scoring = scoring;
        this.scenarioPlayer = scenarioPlayer;
        this.transactions = transactions;
        this.clock = clock;
        this.settings = properties.simulation();
    }

    @Scheduled(fixedDelayString = "${tattle.simulation.interval}")
    void tick() {
        // An empty room costs nothing: no CPU on the server and no writes to the free database
        if (!settings.enabled() || !liveFeed.hasViewers()) {
            return;
        }
        try {
            if (isQuiet()) {
                warmUp();
            }
            ticks++;
            if (ticks % settings.scenarioEvery() == 0) {
                Scenario[] scenarios = Scenario.values();
                scenarioPlayer.play(scenarios[ticks / settings.scenarioEvery() % scenarios.length]);
            } else {
                scoring.score(factory.ordinary(deck.deal(), clock.instant()));
            }
        } catch (DataAccessException problem) {
            log.warn("Skipped a simulated purchase: {}", problem.getMessage());
        }
    }

    /** Fills in the last few minutes so the first visitor of the day does not find an empty page. */
    private void warmUp() {
        Instant now = clock.instant();
        for (int i = WARM_UP_PURCHASES; i > 0; i--) {
            scoring.score(factory.ordinary(deck.deal(), now.minusSeconds(i * 10L)));
        }
        scenarioPlayer.play(Scenario.TWO_PLACES);
    }

    private boolean isQuiet() {
        return !transactions.existsByOccurredAtAfter(clock.instant().minus(Duration.ofMinutes(5)));
    }
}

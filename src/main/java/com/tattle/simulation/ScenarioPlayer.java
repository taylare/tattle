package com.tattle.simulation;

import com.tattle.card.CardProfile;
import com.tattle.scoring.ScoringService;
import com.tattle.transaction.Place;
import com.tattle.transaction.Transaction;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import org.springframework.stereotype.Service;

/** Acts out fraud. It only sends transactions and has no way to tell the rules what to decide. */
@Service
public class ScenarioPlayer {

    private static final int TEST_PURCHASES = 5;

    private final CardDeck deck;
    private final TransactionFactory factory;
    private final ScoringService scoring;
    private final Clock clock;

    ScenarioPlayer(CardDeck deck, TransactionFactory factory, ScoringService scoring, Clock clock) {
        this.deck = deck;
        this.factory = factory;
        this.scoring = scoring;
        this.clock = clock;
    }

    /** Plays the scenario and returns its last transaction, which is the one that matters. */
    public Transaction play(Scenario scenario) {
        CardProfile card = deck.deal();
        return switch (scenario) {
            case TWO_PLACES -> playTwoPlaces(card);
            case CARD_TESTING -> playCardTesting(card);
            case BIG_PURCHASE -> scoring.score(factory.inStore(card, card.home(), "Sofa So Good",
                    timesUsual(card, 14), clock.instant()));
        };
    }

    private Transaction playTwoPlaces(CardProfile card) {
        Instant now = clock.instant();
        Instant earlier = now.minus(Duration.ofMinutes(10));
        boolean seenSince = card.lastSeen() != null && card.lastSeen().at().isAfter(earlier);
        if (!seenSince) {
            scoring.score(factory.inStore(card, card.home(), "Moonbean Coffee", timesUsual(card, 0.5), earlier));
        }
        return scoring.score(factory.inStore(card, farthestCityFrom(card.home()),
                TransactionFactory.pick(World.LUXURY_SHOPS), timesUsual(card, 1.8), now));
    }

    private Transaction playCardTesting(CardProfile card) {
        Instant now = clock.instant();
        for (int i = TEST_PURCHASES; i > 0; i--) {
            long tinyAmount = Math.round(TransactionFactory.between(100, 300));
            scoring.score(factory.online(card, TransactionFactory.pick(World.ONLINE_SHOPS), tinyAmount,
                    now.minusSeconds(i * 12L)));
        }
        return scoring.score(factory.online(card, "Gadget Barn", timesUsual(card, 22), now));
    }

    private Place farthestCityFrom(Place home) {
        // Chooses among the three farthest so the map does not draw the same line every time
        return TransactionFactory.pick(World.CITIES.stream()
                .sorted(Comparator.comparingDouble(home::distanceKmTo).reversed())
                .limit(3)
                .toList());
    }

    private long timesUsual(CardProfile card, double multiple) {
        return Math.round(card.spending().averageCents() * multiple);
    }
}

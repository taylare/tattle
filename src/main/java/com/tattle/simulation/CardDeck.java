package com.tattle.simulation;

import com.tattle.card.CardProfile;
import com.tattle.card.CardProfile.Sighting;
import com.tattle.card.CardProfileRepository;
import com.tattle.card.SpendingPattern;
import com.tattle.transaction.Place;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Random;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Deals cards like a shuffled deck, so each one is used once before any repeats.
 *
 * <p>Picking purely at random would sometimes choose the same card several times in a row and set off
 * the rapid-repeats rule by accident.
 */
@Component
class CardDeck {

    private static final int PRETEND_HISTORY = 30;
    // With too few cards, each would be used so often that ordinary shopping looked like rapid repeats
    private static final int CARDS_EACH = 5;

    private final CardProfileRepository cards;
    private final Deque<String> waiting = new ArrayDeque<>();

    CardDeck(CardProfileRepository cards) {
        this.cards = cards;
    }

    @Order(0)
    @EventListener(ApplicationReadyEvent.class)
    void createCardsOnFirstRun() {
        if (cards.count() > 0) {
            return;
        }
        // A fixed seed gives everyone who runs the project the same cast
        Random random = new Random(42);
        List<CardProfile> profiles = new ArrayList<>();
        for (int i = 0; i < World.CARDHOLDERS.size() * CARDS_EACH; i++) {
            // All of one person's cards share a home city
            int person = i % World.CARDHOLDERS.size();
            Place home = World.CITIES.get(person);
            double averageCents = 1_800 + random.nextInt(7_000);
            // Pretends each purchase differed from the average by about 40 per cent
            double squaredDifferences = Math.pow(averageCents * 0.4, 2) * (PRETEND_HISTORY - 1);
            profiles.add(new CardProfile("card-" + (1001 + i), World.CARDHOLDERS.get(person), home,
                    new SpendingPattern(PRETEND_HISTORY, averageCents, squaredDifferences), (Sighting) null));
        }
        cards.saveAll(profiles);
    }

    synchronized CardProfile deal() {
        if (waiting.isEmpty()) {
            List<String> cardIds = new ArrayList<>(cards.findAll().stream().map(CardProfile::cardId).toList());
            Collections.shuffle(cardIds);
            waiting.addAll(cardIds);
        }
        return cards.findById(waiting.pop()).orElseThrow();
    }
}

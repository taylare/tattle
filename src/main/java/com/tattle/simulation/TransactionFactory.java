package com.tattle.simulation;

import com.tattle.card.CardProfile;
import com.tattle.transaction.IncomingTransaction;
import com.tattle.transaction.Place;
import com.tattle.transaction.TransactionType;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.stereotype.Component;

/** Builds believable transactions. The details differ by type, which is where flexible documents help. */
@Component
class TransactionFactory {

    IncomingTransaction ordinary(CardProfile card, Instant at) {
        // Stays between roughly half and double the card's usual, so ordinary shopping never looks like fraud
        long amountCents = Math.round(card.spending().averageCents() * between(0.5, 1.9));
        int roll = ThreadLocalRandom.current().nextInt(10);
        if (roll < 6) {
            return inStore(card, card.home(), pick(World.SHOPS), amountCents, at);
        }
        if (roll < 9) {
            return online(card, pick(World.ONLINE_SHOPS), amountCents, at);
        }
        return build(card, TransactionType.ATM, "Cash machine", card.home(), amountCents, at,
                Map.of("machine", "ATM-" + ThreadLocalRandom.current().nextInt(100, 999)));
    }

    IncomingTransaction inStore(CardProfile card, Place place, String shop, long amountCents, Instant at) {
        return build(card, TransactionType.IN_STORE, shop, place, amountCents, at,
                Map.of("entry", pick(List.of("tap", "chip")),
                        "terminal", "T-" + ThreadLocalRandom.current().nextInt(1000, 9999)));
    }

    IncomingTransaction online(CardProfile card, String shop, long amountCents, Instant at) {
        return build(card, TransactionType.ONLINE, shop, null, amountCents, at,
                Map.of("device", pick(List.of("phone", "laptop", "tablet"))));
    }

    static <T> T pick(List<T> options) {
        return options.get(ThreadLocalRandom.current().nextInt(options.size()));
    }

    static double between(double low, double high) {
        return ThreadLocalRandom.current().nextDouble(low, high);
    }

    private IncomingTransaction build(CardProfile card, TransactionType type, String merchant, Place place,
            long amountCents, Instant at, Map<String, String> details) {
        return new IncomingTransaction(UUID.randomUUID().toString(), card.cardId(), type, amountCents, merchant,
                place, at, details);
    }
}

package com.tattle.support;

import com.tattle.card.CardProfile;
import com.tattle.card.CardProfile.Sighting;
import com.tattle.card.SpendingPattern;
import com.tattle.config.TattleProperties;
import com.tattle.transaction.IncomingTransaction;
import com.tattle.transaction.Place;
import com.tattle.transaction.TransactionType;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/** Ready-made values, so each test only spells out the part it cares about. */
public final class Samples {

    public static final Instant NOON = Instant.parse("2026-12-22T12:00:00Z");
    public static final Place SYDNEY = new Place("Sydney", "Australia", -33.87, 151.21);
    public static final Place MELBOURNE = new Place("Melbourne", "Australia", -37.81, 144.96);
    public static final Place LONDON = new Place("London", "United Kingdom", 51.51, -0.13);

    public static final TattleProperties SETTINGS = new TattleProperties(
            60,
            new TattleProperties.Rules(
                    new TattleProperties.ImpossibleTravel(70, 900, 100),
                    new TattleProperties.SpendingSpike(40, 5, 4, 5),
                    new TattleProperties.RapidRepeats(35, 5, Duration.ofMinutes(2))),
            null, null, null);

    private Samples() {
    }

    /** A Sydney card that usually spends about $50. */
    public static CardProfile card(String cardId, Sighting lastSeen) {
        SpendingPattern pattern = new SpendingPattern(0, 0, 0);
        for (long amountCents : new long[] {4_000, 5_000, 6_000, 4_500, 5_500, 5_000}) {
            pattern = pattern.include(amountCents);
        }
        return new CardProfile(cardId, "Ada", SYDNEY, pattern, lastSeen);
    }

    public static IncomingTransaction inStore(String cardId, Place place, long amountCents, Instant at) {
        return new IncomingTransaction(UUID.randomUUID().toString(), cardId, TransactionType.IN_STORE, amountCents,
                "Moonbean Coffee", place, at, Map.of("entry", "tap"));
    }

    public static IncomingTransaction online(String cardId, long amountCents, Instant at) {
        return new IncomingTransaction(UUID.randomUUID().toString(), cardId, TransactionType.ONLINE, amountCents,
                "Teapot Club", null, at, Map.of("device", "phone"));
    }
}

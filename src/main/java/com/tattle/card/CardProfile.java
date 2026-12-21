package com.tattle.card;

import com.tattle.transaction.Place;
import com.tattle.transaction.Transaction;
import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** What Tattle knows about a card, kept in one document so scoring needs a single lookup. */
@Document("cardProfiles")
public record CardProfile(
        @Id String cardId,
        String cardholder,
        Place home,
        SpendingPattern spending,
        Sighting lastSeen) {

    /** The last place the card was physically used. */
    public record Sighting(Place place, Instant at) {
    }

    public CardProfile withSpending(long amountCents) {
        return new CardProfile(cardId, cardholder, home, spending.include(amountCents), lastSeen);
    }

    /** Events can arrive late, so an older sighting never replaces a newer one. */
    public CardProfile withSighting(Transaction transaction) {
        boolean isNewer = lastSeen == null || transaction.occurredAt().isAfter(lastSeen.at());
        if (!transaction.type().isInPerson() || !isNewer) {
            return this;
        }
        return new CardProfile(cardId, cardholder, home, spending,
                new Sighting(transaction.place(), transaction.occurredAt()));
    }
}

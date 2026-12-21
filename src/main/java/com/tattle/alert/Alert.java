package com.tattle.alert;

import com.tattle.card.CardProfile;
import com.tattle.rules.RiskReason;
import com.tattle.transaction.Place;
import com.tattle.transaction.Transaction;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * A finished explanation, not a set of links to go and look up. Copying the evidence in means the
 * dashboard needs one read, and the alert still makes sense after its transactions have expired.
 *
 * @param lastSeen where the card was before this transaction, or null if it has not been seen
 * @param evidence the transactions behind the alert, oldest first and ending with the one that raised it
 */
@Document("alerts")
public record Alert(
        @Id String id,
        String cardId,
        String cardholder,
        long amountCents,
        String merchant,
        Place place,
        CardProfile.Sighting lastSeen,
        int riskScore,
        List<RiskReason> reasons,
        List<Evidence> evidence,
        Instant createdAt) {

    private static final int MAX_EVIDENCE = 8;

    public record Evidence(Instant occurredAt, String merchant, String city, long amountCents) {
    }

    public static Alert raise(Transaction transaction, CardProfile profile, List<Transaction> recent, Instant now) {
        List<Evidence> evidence = new ArrayList<>();
        evidence.add(toEvidence(transaction));
        // "recent" is newest first, so the cap keeps the purchases closest to the alert
        recent.stream().limit(MAX_EVIDENCE - 1).map(Alert::toEvidence).forEach(evidence::add);

        // The transaction's id doubles as the alert's, so one transaction can never raise two alerts
        return new Alert(transaction.id(), transaction.cardId(), transaction.cardholder(), transaction.amountCents(),
                transaction.merchant(), transaction.place(), profile.lastSeen(), transaction.riskScore(),
                transaction.reasons(), evidence.reversed(), now);
    }

    private static Evidence toEvidence(Transaction transaction) {
        String city = transaction.place() == null ? "online" : transaction.place().city();
        return new Evidence(transaction.occurredAt(), transaction.merchant(), city, transaction.amountCents());
    }
}

package com.tattle.rules;

import com.tattle.card.CardProfile.Sighting;
import com.tattle.config.TattleProperties;
import com.tattle.transaction.IncomingTransaction;
import java.time.Duration;
import java.util.Locale;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** Fires when a card is used in two places nobody could travel between in time. */
@Component
class ImpossibleTravelRule implements FraudRule {

    private final TattleProperties.ImpossibleTravel settings;

    ImpossibleTravelRule(TattleProperties properties) {
        this.settings = properties.rules().impossibleTravel();
    }

    @Override
    public Optional<RiskReason> evaluate(IncomingTransaction transaction, CardContext context) {
        Sighting lastSeen = context.profile().lastSeen();
        if (!transaction.type().isInPerson() || lastSeen == null) {
            return Optional.empty();
        }

        double distanceKm = lastSeen.place().distanceKmTo(transaction.place());
        // Late events can predate the last sighting, and the journey is just as impossible backwards
        Duration elapsed = Duration.between(lastSeen.at(), transaction.occurredAt()).abs();
        double reachableKm = settings.maxSpeedKmh() * elapsed.toSeconds() / 3600.0;

        // Comparing distances rather than speeds avoids dividing by zero for simultaneous events
        if (distanceKm < settings.minDistanceKm() || distanceKm <= reachableKm) {
            return Optional.empty();
        }

        String explanation = String.format(Locale.ENGLISH, "Used in %s and %s %s. They are %,.0f km apart.",
                lastSeen.place().city(), transaction.place().city(), describe(elapsed), distanceKm);
        return Optional.of(new RiskReason("IMPOSSIBLE_TRAVEL", settings.points(), explanation));
    }

    private String describe(Duration elapsed) {
        long minutes = elapsed.toMinutes();
        if (minutes < 1) {
            return "within a minute";
        }
        if (minutes < 120) {
            return "within " + (minutes + 1) + " minutes";
        }
        return "within " + (elapsed.toHours() + 1) + " hours";
    }
}

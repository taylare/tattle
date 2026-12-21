package com.tattle.rules;

import static com.tattle.support.Samples.LONDON;
import static com.tattle.support.Samples.MELBOURNE;
import static com.tattle.support.Samples.NOON;
import static com.tattle.support.Samples.SYDNEY;
import static org.assertj.core.api.Assertions.assertThat;

import com.tattle.card.CardProfile.Sighting;
import com.tattle.support.Samples;
import com.tattle.transaction.IncomingTransaction;
import com.tattle.transaction.Place;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ImpossibleTravelRuleTest {

    private final ImpossibleTravelRule rule = new ImpossibleTravelRule(Samples.SETTINGS);

    @Test
    void sydneyToLondonInTenMinutesIsImpossible() {
        assertThat(travel(LONDON, Duration.ofMinutes(10))).hasValueSatisfying(reason -> {
            assertThat(reason.points()).isEqualTo(70);
            assertThat(reason.explanation()).startsWith("Used in Sydney and London within 11 minutes. They are 16,9");
        });
    }

    @Test
    void sydneyToLondonInADayIsAFlight() {
        assertThat(travel(LONDON, Duration.ofHours(24))).isEmpty();
    }

    @Test
    void sydneyToMelbourneInTwoHoursIsAFlight() {
        assertThat(travel(MELBOURNE, Duration.ofHours(2))).isEmpty();
    }

    @Test
    void twoPlacesAtTheSameInstantIsImpossible() {
        assertThat(travel(LONDON, Duration.ZERO)).isPresent();
    }

    @Test
    void lateEventFromBeforeTheLastSightingStillCounts() {
        assertThat(travel(LONDON, Duration.ofMinutes(-10))).isPresent();
    }

    @Test
    void onlinePurchasesHaveNoLocationToCompare() {
        IncomingTransaction online = Samples.online("card-1", 5_000, NOON);
        assertThat(rule.evaluate(online, seenInSydney())).isEmpty();
    }

    @Test
    void firstEverSightingIsFine() {
        IncomingTransaction first = Samples.inStore("card-1", LONDON, 5_000, NOON);
        assertThat(rule.evaluate(first, new CardContext(Samples.card("card-1", null), List.of()))).isEmpty();
    }

    private Optional<RiskReason> travel(Place destination, Duration after) {
        return rule.evaluate(Samples.inStore("card-1", destination, 5_000, NOON.plus(after)), seenInSydney());
    }

    private CardContext seenInSydney() {
        return new CardContext(Samples.card("card-1", new Sighting(SYDNEY, NOON)), List.of());
    }
}

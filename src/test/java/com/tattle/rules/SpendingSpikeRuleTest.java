package com.tattle.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.tattle.card.CardProfile;
import com.tattle.card.SpendingPattern;
import com.tattle.support.Samples;
import java.util.List;
import java.util.Optional;
import org.assertj.core.data.Offset;
import org.junit.jupiter.api.Test;

class SpendingSpikeRuleTest {

    private final SpendingSpikeRule rule = new SpendingSpikeRule(Samples.SETTINGS);

    @Test
    void tenTimesTheUsualIsASpike() {
        assertThat(spend(50_000, Samples.card("card-1", null).spending())).hasValueSatisfying(reason ->
                assertThat(reason.explanation()).isEqualTo("$500.00 is 10 times this card's usual $50.00."));
    }

    @Test
    void exactlyTheLimitIsAllowed() {
        assertThat(spend(25_000, Samples.card("card-1", null).spending())).isEmpty();
        assertThat(spend(25_001, Samples.card("card-1", null).spending())).isPresent();
    }

    @Test
    void newCardsHaveNoUsualYet() {
        assertThat(spend(500_000, new SpendingPattern(0, 0, 0).include(5_000))).isEmpty();
    }

    @Test
    void runningTotalsMatchTheTextbookAnswer() {
        SpendingPattern pattern = new SpendingPattern(0, 0, 0);
        for (long amount : new long[] {2, 4, 4, 4, 5, 5, 7, 9}) {
            pattern = pattern.include(amount);
        }
        assertThat(pattern.averageCents()).isCloseTo(5, Offset.offset(1e-9));
        // Sample standard deviation: the square root of 32 / 7
        assertThat(pattern.standardDeviationCents()).isCloseTo(2.13809, Offset.offset(1e-5));
    }

    private Optional<RiskReason> spend(long amountCents, SpendingPattern usual) {
        CardProfile card = new CardProfile("card-1", "Ada", Samples.SYDNEY, usual, null);
        return rule.evaluate(Samples.online("card-1", amountCents, Samples.NOON), new CardContext(card, List.of()));
    }
}

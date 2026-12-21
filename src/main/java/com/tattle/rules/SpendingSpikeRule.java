package com.tattle.rules;

import com.tattle.card.SpendingPattern;
import com.tattle.config.TattleProperties;
import com.tattle.transaction.IncomingTransaction;
import java.util.Locale;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** Fires when an amount is far above what this particular card normally spends. */
@Component
class SpendingSpikeRule implements FraudRule {

    private final TattleProperties.SpendingSpike settings;

    SpendingSpikeRule(TattleProperties properties) {
        this.settings = properties.rules().spendingSpike();
    }

    @Override
    public Optional<RiskReason> evaluate(IncomingTransaction transaction, CardContext context) {
        SpendingPattern usual = context.profile().spending();
        if (usual.purchases() < settings.minHistory()) {
            return Optional.empty();
        }

        // Both limits matter. Deviations alone would flag a $6 coffee on a card that always spends $5
        double byMultiple = usual.averageCents() * settings.timesUsual();
        double byDeviation = usual.averageCents() + usual.standardDeviationCents() * settings.deviations();
        if (transaction.amountCents() <= Math.max(byMultiple, byDeviation)) {
            return Optional.empty();
        }

        String explanation = String.format(Locale.ENGLISH, "$%,.2f is %.0f times this card's usual $%,.2f.",
                transaction.amountCents() / 100.0,
                transaction.amountCents() / usual.averageCents(),
                usual.averageCents() / 100.0);
        return Optional.of(new RiskReason("SPENDING_SPIKE", settings.points(), explanation));
    }
}

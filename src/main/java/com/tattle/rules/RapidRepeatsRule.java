package com.tattle.rules;

import com.tattle.config.TattleProperties;
import com.tattle.transaction.IncomingTransaction;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** Fires on a burst of purchases, which is how thieves check whether a stolen card still works. */
@Component
class RapidRepeatsRule implements FraudRule {

    private final TattleProperties.RapidRepeats settings;

    RapidRepeatsRule(TattleProperties properties) {
        this.settings = properties.rules().rapidRepeats();
    }

    @Override
    public Optional<RiskReason> evaluate(IncomingTransaction transaction, CardContext context) {
        // The new purchase is not saved yet, so it is counted separately
        int purchases = context.recent().size() + 1;
        if (purchases < settings.purchases()) {
            return Optional.empty();
        }
        String explanation = purchases + " purchases within " + settings.window().toMinutes() + " minutes.";
        return Optional.of(new RiskReason("RAPID_REPEATS", settings.points(), explanation));
    }
}

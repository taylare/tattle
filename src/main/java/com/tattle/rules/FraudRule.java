package com.tattle.rules;

import com.tattle.transaction.IncomingTransaction;
import java.util.Optional;

/** One reason to be suspicious. Adding a rule means adding a class; nothing else changes. */
public interface FraudRule {

    /** Returns a reason if the rule fires, or empty if the transaction looks normal. */
    Optional<RiskReason> evaluate(IncomingTransaction transaction, CardContext context);
}

package com.tattle.scoring;

import com.tattle.alert.Alert;
import com.tattle.alert.AlertRepository;
import com.tattle.card.CardProfile;
import com.tattle.card.CardProfileRepository;
import com.tattle.config.TattleProperties;
import com.tattle.rules.CardContext;
import com.tattle.rules.FraudRule;
import com.tattle.rules.RiskReason;
import com.tattle.transaction.IncomingTransaction;
import com.tattle.transaction.Transaction;
import com.tattle.transaction.TransactionRepository;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;

/** Runs every rule over a transaction, stores the result and raises an alert when the score is high. */
@Service
public class ScoringService {

    private static final int MAX_SCORE = 100;

    private final List<FraudRule> rules;
    private final CardProfileRepository cards;
    private final TransactionRepository transactions;
    private final AlertRepository alerts;
    private final CardLocks cardLocks;
    private final Clock clock;
    private final int alertThreshold;
    private final Duration recentWindow;

    ScoringService(List<FraudRule> rules, CardProfileRepository cards, TransactionRepository transactions,
            AlertRepository alerts, CardLocks cardLocks, Clock clock, TattleProperties properties) {
        this.rules = rules;
        this.cards = cards;
        this.transactions = transactions;
        this.alerts = alerts;
        this.cardLocks = cardLocks;
        this.clock = clock;
        this.alertThreshold = properties.alertThreshold();
        this.recentWindow = properties.rules().rapidRepeats().window();
    }

    /**
     * Scores one transaction. Without the lock, two purchases arriving together would each miss the
     * other, and a burst could slip through.
     */
    public Transaction score(IncomingTransaction incoming) {
        return cardLocks.withLock(incoming.cardId(), () -> transactions.findByEventId(incoming.eventId())
                .orElseGet(() -> scoreNew(incoming)));
    }

    private Transaction scoreNew(IncomingTransaction incoming) {
        CardProfile profile = cards.findById(incoming.cardId())
                .orElseThrow(() -> new IllegalArgumentException("Unknown card " + incoming.cardId()));
        List<Transaction> recent = transactions.findForCardBetween(
                incoming.cardId(), incoming.occurredAt().minus(recentWindow), incoming.occurredAt());

        CardContext context = new CardContext(profile, recent);
        List<RiskReason> reasons = rules.stream()
                .map(rule -> rule.evaluate(incoming, context))
                .flatMap(Optional::stream)
                .toList();
        int score = Math.min(MAX_SCORE, reasons.stream().mapToInt(RiskReason::points).sum());

        Transaction saved = transactions.save(toTransaction(incoming, profile, score, reasons));
        if (saved.riskLevel() == RiskLevel.ALERT) {
            alerts.save(Alert.raise(saved, profile, recent, clock.instant()));
        }
        updateProfile(profile, saved);
        return saved;
    }

    private void updateProfile(CardProfile profile, Transaction transaction) {
        CardProfile updated = profile;
        // Only spotless purchases shape what "usual" means, otherwise fraud slowly starts to look normal
        if (transaction.riskLevel() == RiskLevel.CLEAR) {
            updated = updated.withSpending(transaction.amountCents());
        }
        // A thief's location must not become the card's location, or the real owner gets flagged next
        if (transaction.riskLevel() != RiskLevel.ALERT) {
            updated = updated.withSighting(transaction);
        }
        if (updated != profile) {
            cards.save(updated);
        }
    }

    private Transaction toTransaction(IncomingTransaction incoming, CardProfile profile, int score,
            List<RiskReason> reasons) {
        return new Transaction(null, incoming.eventId(), incoming.cardId(), profile.cardholder(), incoming.type(),
                incoming.amountCents(), incoming.merchant(), incoming.place(), incoming.occurredAt(),
                incoming.details(), score, RiskLevel.of(score, alertThreshold), reasons);
    }
}

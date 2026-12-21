package com.tattle.card;

/**
 * A running average and spread of what a card normally spends.
 *
 * <p>Uses Welford's method, which updates both from the newest amount alone. The card's history
 * never has to be re-read, however long it gets.
 */
public record SpendingPattern(long purchases, double averageCents, double squaredDifferences) {

    public SpendingPattern include(long amountCents) {
        long newCount = purchases + 1;
        double gapBefore = amountCents - averageCents;
        double newAverage = averageCents + gapBefore / newCount;
        double gapAfter = amountCents - newAverage;
        return new SpendingPattern(newCount, newAverage, squaredDifferences + gapBefore * gapAfter);
    }

    public double standardDeviationCents() {
        return purchases < 2 ? 0 : Math.sqrt(squaredDifferences / (purchases - 1));
    }
}

package com.tattle.scoring;

public enum RiskLevel {
    /** No rule fired. */
    CLEAR,
    /** Something was unusual, but not enough to bother anyone about. */
    WATCH,
    /** Suspicious enough to raise an alert. */
    ALERT;

    static RiskLevel of(int score, int alertThreshold) {
        if (score == 0) {
            return CLEAR;
        }
        return score < alertThreshold ? WATCH : ALERT;
    }
}

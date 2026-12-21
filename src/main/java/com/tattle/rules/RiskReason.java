package com.tattle.rules;

/** Why a rule fired, in words a cardholder would understand. */
public record RiskReason(String rule, int points, String explanation) {
}

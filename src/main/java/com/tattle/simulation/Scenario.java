package com.tattle.simulation;

/** The kinds of trouble a visitor can cause. */
public enum Scenario {
    /** The card is used at home, then on the other side of the world minutes later. */
    TWO_PLACES,
    /** A thief tries a few tiny purchases, then goes big once they know the card works. */
    CARD_TESTING,
    /** One unusually large purchase. Odd, but people do buy sofas, so this should not raise an alert. */
    BIG_PURCHASE
}

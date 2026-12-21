package com.tattle.rules;

import com.tattle.card.CardProfile;
import com.tattle.transaction.Transaction;
import java.util.List;

/**
 * Everything a rule may look at besides the transaction itself. Loading it once keeps the rules
 * free of database calls, so they are fast and simple to test.
 *
 * @param recent the card's transactions from the rapid-repeats window, newest first
 */
public record CardContext(CardProfile profile, List<Transaction> recent) {
}

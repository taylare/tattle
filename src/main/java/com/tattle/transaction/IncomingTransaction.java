package com.tattle.transaction;

import java.time.Instant;
import java.util.Map;

/**
 * A transaction as it arrives, before scoring.
 *
 * @param eventId     the sender's id, used to ignore repeats of the same event
 * @param amountCents whole cents, so money never touches floating point
 * @param place       null for online purchases
 * @param details     fields that only make sense for this type, such as a terminal or a device
 */
public record IncomingTransaction(
        String eventId,
        String cardId,
        TransactionType type,
        long amountCents,
        String merchant,
        Place place,
        Instant occurredAt,
        Map<String, String> details) {
}

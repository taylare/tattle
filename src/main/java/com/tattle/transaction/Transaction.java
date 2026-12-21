package com.tattle.transaction;

import com.tattle.rules.RiskReason;
import com.tattle.scoring.RiskLevel;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** A scored transaction, as stored. */
@Document("transactions")
public record Transaction(
        @Id String id,
        String eventId,
        String cardId,
        String cardholder,
        TransactionType type,
        long amountCents,
        String merchant,
        Place place,
        Instant occurredAt,
        Map<String, String> details,
        int riskScore,
        RiskLevel riskLevel,
        List<RiskReason> reasons) {
}

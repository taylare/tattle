package com.tattle.dashboard;

import com.tattle.alert.Alert;
import com.tattle.alert.AlertRepository;
import com.tattle.transaction.Transaction;
import com.tattle.transaction.TransactionRepository;
import java.util.List;
import java.util.Map;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class DashboardController {

    private final AlertRepository alerts;
    private final TransactionRepository transactions;
    private final StatsService stats;
    private final MongoTemplate mongo;

    DashboardController(AlertRepository alerts, TransactionRepository transactions, StatsService stats,
            MongoTemplate mongo) {
        this.alerts = alerts;
        this.transactions = transactions;
        this.stats = stats;
        this.mongo = mongo;
    }

    @GetMapping("/api/alerts")
    List<Alert> latestAlerts() {
        return alerts.findTop20ByOrderByCreatedAtDesc();
    }

    @GetMapping("/api/transactions")
    List<Transaction> latestTransactions() {
        return transactions.findTop25ByOrderByOccurredAtDesc();
    }

    @GetMapping("/api/stats")
    DashboardStats stats() {
        return stats.lastDay();
    }

    /** Asks the database too, because the app is no use without it. */
    @GetMapping("/api/health")
    Map<String, String> health() {
        mongo.executeCommand(new Document("ping", 1));
        return Map.of("status", "UP");
    }
}

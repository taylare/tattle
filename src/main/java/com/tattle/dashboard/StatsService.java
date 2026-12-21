package com.tattle.dashboard;

import static org.springframework.data.mongodb.core.aggregation.Aggregation.group;
import static org.springframework.data.mongodb.core.aggregation.Aggregation.match;
import static org.springframework.data.mongodb.core.aggregation.Aggregation.newAggregation;
import static org.springframework.data.mongodb.core.aggregation.Aggregation.unwind;

import com.tattle.dashboard.DashboardStats.RuleCount;
import com.tattle.scoring.RiskLevel;
import com.tattle.transaction.Transaction;
import java.time.Clock;
import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.stereotype.Service;

/** Lets MongoDB do the counting, so a day of transactions is never loaded into the app's memory. */
@Service
class StatsService {

    private static final Duration PERIOD = Duration.ofHours(24);

    private final MongoTemplate mongo;
    private final Clock clock;

    StatsService(MongoTemplate mongo, Clock clock) {
        this.mongo = mongo;
        this.clock = clock;
    }

    private record LevelTotal(String id, long count, long cents) {
    }

    private record RuleTotal(String id, long count) {
    }

    DashboardStats lastDay() {
        Criteria withinPeriod = Criteria.where("occurredAt").gte(clock.instant().minus(PERIOD));

        Map<String, LevelTotal> byLevel = mongo.aggregate(newAggregation(
                        match(withinPeriod),
                        group("riskLevel").count().as("count").sum("amountCents").as("cents")),
                        Transaction.class, LevelTotal.class)
                .getMappedResults().stream()
                .collect(Collectors.toMap(LevelTotal::id, Function.identity()));

        List<RuleCount> rulesFired = mongo.aggregate(newAggregation(
                        match(withinPeriod),
                        unwind("reasons"),
                        group("reasons.rule").count().as("count")),
                        Transaction.class, RuleTotal.class)
                .getMappedResults().stream()
                .map(total -> new RuleCount(total.id(), total.count()))
                .sorted(Comparator.comparingLong(RuleCount::count).reversed())
                .toList();

        LevelTotal alerted = byLevel.getOrDefault(RiskLevel.ALERT.name(), new LevelTotal("", 0, 0));
        LevelTotal watched = byLevel.getOrDefault(RiskLevel.WATCH.name(), new LevelTotal("", 0, 0));
        long checked = byLevel.values().stream().mapToLong(LevelTotal::count).sum();
        return new DashboardStats(checked, watched.count(), alerted.count(), alerted.cents(), rulesFired);
    }
}

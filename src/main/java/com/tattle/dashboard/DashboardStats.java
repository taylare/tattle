package com.tattle.dashboard;

import java.util.List;

/** @param rulesFired how often each rule spoke up, most frequent first */
public record DashboardStats(long checked, long watched, long alerted, long alertedCents, List<RuleCount> rulesFired) {

    public record RuleCount(String rule, long count) {
    }
}

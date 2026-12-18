package com.betterme.analytics.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/** The two timers: an hourly check for reports that are due, and a nightly goal-progress snapshot. */
@Component
@ConditionalOnProperty(name = "betterme.analytics.scheduling.enabled", havingValue = "true", matchIfMissing = true)
public class WeeklyReportScheduler {
    private static final Logger log = LoggerFactory.getLogger(WeeklyReportScheduler.class);

    private final AnalyticsService analytics;
    private final ZoneId zone;

    public WeeklyReportScheduler(AnalyticsService analytics,
                                 @Value("${betterme.analytics.default-zone:Asia/Dhaka}") String zone) {
        this.analytics = analytics;
        this.zone = ZoneId.of(zone);
    }

    @Scheduled(cron = "0 10 * * * *", zone = "${betterme.analytics.default-zone:Asia/Dhaka}")
    public void sendWeeklyReports() {
        int sent = analytics.sendDueReports(Instant.now());
        if (sent > 0) log.info("Sent {} weekly report(s).", sent);
    }

    @Scheduled(cron = "0 30 23 * * *", zone = "${betterme.analytics.default-zone:Asia/Dhaka}")
    public void recordGoalSnapshots() {
        int done = analytics.recordSnapshots(LocalDate.now(zone));
        log.info("Recorded goal snapshots for {} user(s).", done);
    }
}

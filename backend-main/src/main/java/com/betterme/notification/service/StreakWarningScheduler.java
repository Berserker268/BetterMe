package com.betterme.notification.service;

import com.betterme.rewards.repository.UserProgressRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import java.time.LocalDate;

@Component
public class StreakWarningScheduler {
    private final UserProgressRepository progress;
    private final StreakWarningService warnings;
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(StreakWarningScheduler.class);
    public StreakWarningScheduler(UserProgressRepository progress, StreakWarningService warnings) {
        this.progress = progress; this.warnings = warnings;
    }
    // Uses the same server-local day as Rewards check-ins. Retry hourly, 8 PM through 11 PM.
    @Scheduled(cron = "0 0 20-23 * * *")
    public void warnAtRiskStreaks() {
        LocalDate today = LocalDate.now();
        for (Long id : progress.streaksAtRisk(today.minusDays(1))) {
            try { warnings.warn(id, today); }
            catch (Exception e) { log.warn("Could not deliver streak warning for progress {}", id, e); }
        }
    }
}

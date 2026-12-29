package com.betterme.challenge;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class ChallengeScheduler {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ChallengeScheduler.class);
    private final ChallengeRepository challenges;
    private final ChallengeService service;
    public ChallengeScheduler(ChallengeRepository challenges, ChallengeService service) {
        this.challenges = challenges; this.service = service;
    }
    // Hourly retries are safe: the member reminder date commits with its notification.
    @Scheduled(cron = "${betterme.challenges.reminder-cron:0 0 9-23 * * *}", zone = "${betterme.challenges.zone:Asia/Dhaka}")
    public void remind() {
        for (Long id : challenges.due(service.today())) {
            try { service.daily(id); }
            catch (RuntimeException error) { log.warn("Challenge {} daily update failed", id, error); }
        }
    }
}

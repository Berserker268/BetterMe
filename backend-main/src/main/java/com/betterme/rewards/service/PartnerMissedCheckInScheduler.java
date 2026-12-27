package com.betterme.rewards.service;

import com.betterme.rewards.model.AccountabilityPartnership;
import com.betterme.rewards.model.PartnershipStatus;
import com.betterme.rewards.repository.AccountabilityPartnershipRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

@Component
public class PartnerMissedCheckInScheduler {

    private static final Logger log = LoggerFactory.getLogger(PartnerMissedCheckInScheduler.class);

    private final AccountabilityPartnershipRepository partnershipRepository;
    private final PartnerMissedCheckInService missedCheckInService;

    public PartnerMissedCheckInScheduler(
            AccountabilityPartnershipRepository partnershipRepository,
            PartnerMissedCheckInService missedCheckInService) {

        this.partnershipRepository = partnershipRepository;
        this.missedCheckInService = missedCheckInService;
    }

    // Runs hourly 8:15 PM - 11:15 PM in server timezone, aligned with StreakWarningScheduler.
    @Scheduled(cron = "0 15 20-23 * * *")
    public void notifyPartnersOfMissedCheckIns() {
        LocalDate today = LocalDate.now();
        for (AccountabilityPartnership partnership : partnershipRepository.findByStatus(PartnershipStatus.ACCEPTED)) {
            try {
                missedCheckInService.notifyMissedForPartnership(partnership.getId(), today);
            } catch (Exception ex) {
                log.warn("Could not send missed check-in alert for partnership {}", partnership.getId(), ex);
            }
        }
    }
}

package com.betterme.rewards.service;

import com.betterme.notification.model.NotificationType;
import com.betterme.notification.service.NotificationService;
import com.betterme.rewards.model.AccountabilityPartnership;
import com.betterme.rewards.model.PartnershipProgress;
import com.betterme.rewards.model.PartnershipStatus;
import com.betterme.rewards.repository.AccountabilityPartnershipRepository;
import com.betterme.rewards.repository.PartnershipCheckInRepository;
import com.betterme.rewards.repository.PartnershipProgressRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

@Service
public class PartnerMissedCheckInService {

    private final AccountabilityPartnershipRepository partnershipRepository;
    private final PartnershipCheckInRepository checkInRepository;
    private final PartnershipProgressRepository progressRepository;
    private final NotificationService notificationService;

    public PartnerMissedCheckInService(
            AccountabilityPartnershipRepository partnershipRepository,
            PartnershipCheckInRepository checkInRepository,
            PartnershipProgressRepository progressRepository,
            NotificationService notificationService) {

        this.partnershipRepository = partnershipRepository;
        this.checkInRepository = checkInRepository;
        this.progressRepository = progressRepository;
        this.notificationService = notificationService;
    }

    /**
     * Notifies each partner at most once per day if the other user has not checked in yet.
     * Skips partnerships accepted today so brand-new partners aren't alerted prematurely.
     */
    @Transactional
    public int notifyMissedForPartnership(Long partnershipId, LocalDate today) {
        AccountabilityPartnership partnership = partnershipRepository.findByIdForUpdate(partnershipId).orElse(null);
        if (partnership == null || partnership.getStatus() != PartnershipStatus.ACCEPTED) {
            return 0;
        }
        if (partnership.getRespondedAt() != null && !partnership.getRespondedAt().toLocalDate().isBefore(today)) {
            return 0;
        }

        PartnershipProgress progress = progressRepository.findByPartnershipId(partnershipId).orElse(null);
        boolean legacyToday = progress != null && today.equals(progress.getCheckInDate());

        boolean requesterDone = checkInRepository.existsByPartnershipIdAndUserIdAndCheckInDate(
                partnershipId, partnership.getRequester().getId(), today)
                || (legacyToday && progress.isRequesterCheckedIn());

        boolean recipientDone = checkInRepository.existsByPartnershipIdAndUserIdAndCheckInDate(
                partnershipId, partnership.getRecipient().getId(), today)
                || (legacyToday && progress.isRecipientCheckedIn());

        int sent = 0;

        if (!requesterDone && !today.equals(partnership.getLastRequesterMissedAlertDate())) {
            partnership.setLastRequesterMissedAlertDate(today);
            notificationService.createNotification(
                    partnership.getRecipient(),
                    NotificationType.STREAK,
                    partnership.getRequester().getFullName()
                            + " hasn't completed today's shared check-in yet. Send a friendly nudge to protect your streak!",
                    "/rewards#accountability-hub"
            );
            sent++;
        }

        if (!recipientDone && !today.equals(partnership.getLastRecipientMissedAlertDate())) {
            partnership.setLastRecipientMissedAlertDate(today);
            notificationService.createNotification(
                    partnership.getRequester(),
                    NotificationType.STREAK,
                    partnership.getRecipient().getFullName()
                            + " hasn't completed today's shared check-in yet. Send a friendly nudge to protect your streak!",
                    "/rewards#accountability-hub"
            );
            sent++;
        }

        if (sent > 0) {
            partnershipRepository.save(partnership);
        }
        return sent;
    }
}

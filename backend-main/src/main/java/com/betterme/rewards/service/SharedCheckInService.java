package com.betterme.rewards.service;

import com.betterme.rewards.dto.SharedCheckInResponse;
import com.betterme.rewards.model.*;
import com.betterme.rewards.repository.*;

import com.betterme.user.User;
import com.betterme.user.UserRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

@Service
public class SharedCheckInService {

    private final PartnershipProgressRepository progressRepository;
    private final AccountabilityPartnershipRepository partnershipRepository;
    private final UserRepository userRepository;

    public SharedCheckInService(
            PartnershipProgressRepository progressRepository,
            AccountabilityPartnershipRepository partnershipRepository,
            UserRepository userRepository) {

        this.progressRepository = progressRepository;
        this.partnershipRepository = partnershipRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public SharedCheckInResponse checkIn(Long partnershipId, String email) {

        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new IllegalArgumentException("User not found."));

        AccountabilityPartnership partnership =
                partnershipRepository.findById(partnershipId)
                        .orElseThrow(() ->
                                new IllegalArgumentException("Partnership not found."));

        if (partnership.getStatus() != PartnershipStatus.ACCEPTED) {
            throw new IllegalArgumentException("Partnership is not active.");
        }

        boolean isRequester =
                partnership.getRequester().getId().equals(user.getId());

        boolean isRecipient =
                partnership.getRecipient().getId().equals(user.getId());

        if (!isRequester && !isRecipient) {
            throw new IllegalArgumentException(
                    "You are not part of this partnership.");
        }

        PartnershipProgress progress =
                progressRepository.findByPartnershipId(partnershipId)
                        .orElseGet(() -> {
                            PartnershipProgress newProgress =
                                    new PartnershipProgress();
                            newProgress.setPartnership(partnership);
                            return newProgress;
                        });

        LocalDate today = LocalDate.now();

        if (progress.getCheckInDate() == null
                || !today.equals(progress.getCheckInDate())) {

            progress.setCheckInDate(today);
            progress.setRequesterCheckedIn(false);
            progress.setRecipientCheckedIn(false);
        }

        if (isRequester) {
            progress.setRequesterCheckedIn(true);
        } else {
            progress.setRecipientCheckedIn(true);
        }

        if (progress.isRequesterCheckedIn()
                && progress.isRecipientCheckedIn()
                && !today.equals(progress.getLastCheckInDate())) {

            LocalDate yesterday = today.minusDays(1);

            if (yesterday.equals(progress.getLastCheckInDate())) {
                progress.setCurrentStreak(
                        progress.getCurrentStreak() + 1);
            } else {
                progress.setCurrentStreak(1);
            }

            if (progress.getCurrentStreak()
                    > progress.getLongestStreak()) {

                progress.setLongestStreak(
                        progress.getCurrentStreak());
            }

            progress.setLastCheckInDate(today);
        }

        progressRepository.save(progress);

        return new SharedCheckInResponse(
                progress.getCurrentStreak(),
                progress.getLongestStreak(),
                progress.getLastCheckInDate(),
                progress.isRequesterCheckedIn(),
                progress.isRecipientCheckedIn()
        );
    }
    @Transactional(readOnly = true)
public SharedCheckInResponse getCheckInStatus(
        Long partnershipId, String email) {

    User user = userRepository.findByEmail(email)
            .orElseThrow(() ->
                    new IllegalArgumentException("User not found."));

    AccountabilityPartnership partnership =
            partnershipRepository.findById(partnershipId)
                    .orElseThrow(() ->
                            new IllegalArgumentException("Partnership not found."));

    boolean isRequester =
            partnership.getRequester().getId().equals(user.getId());

    boolean isRecipient =
            partnership.getRecipient().getId().equals(user.getId());

    if (!isRequester && !isRecipient) {
        throw new IllegalArgumentException(
                "You are not part of this partnership.");
    }

    if (partnership.getStatus() != PartnershipStatus.ACCEPTED) {
        throw new IllegalArgumentException(
                "Partnership is not active.");
    }

    PartnershipProgress progress =
            progressRepository.findByPartnershipId(partnershipId)
                    .orElse(null);

    if (progress == null) {
        return new SharedCheckInResponse(
                0, 0, null, false, false
        );
    }

  LocalDate today = LocalDate.now();

boolean isToday = today.equals(progress.getCheckInDate());

int currentStreak = progress.getCurrentStreak();

if (progress.getLastCheckInDate() != null
        && progress.getLastCheckInDate().isBefore(today.minusDays(1))) {
    currentStreak = 0;
}

return new SharedCheckInResponse(
        currentStreak,
        progress.getLongestStreak(),
        progress.getLastCheckInDate(),
        isToday && progress.isRequesterCheckedIn(),
        isToday && progress.isRecipientCheckedIn()
);
}
}
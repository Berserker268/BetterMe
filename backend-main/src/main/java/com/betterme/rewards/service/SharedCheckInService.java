package com.betterme.rewards.service;

import com.betterme.notification.model.NotificationType;
import com.betterme.notification.service.NotificationService;
import com.betterme.rewards.dto.SharedCheckInHistoryItemResponse;
import com.betterme.rewards.dto.SharedCheckInResponse;
import com.betterme.rewards.model.AccountabilityPartnership;
import com.betterme.rewards.model.CheckInVerificationStatus;
import com.betterme.rewards.model.PartnershipCheckIn;
import com.betterme.rewards.model.PartnershipProgress;
import com.betterme.rewards.model.PartnershipStatus;
import com.betterme.rewards.repository.AccountabilityPartnershipRepository;
import com.betterme.rewards.repository.PartnershipCheckInRepository;
import com.betterme.rewards.repository.PartnershipProgressRepository;
import com.betterme.user.User;
import com.betterme.user.UserRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class SharedCheckInService {

    private static final int DEFAULT_HISTORY_LIMIT = 60;
    private static final int MAX_HISTORY_LIMIT = 180;

    private final PartnershipProgressRepository progressRepository;
    private final PartnershipCheckInRepository checkInRepository;
    private final AccountabilityPartnershipRepository partnershipRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;

    public SharedCheckInService(
            PartnershipProgressRepository progressRepository,
            PartnershipCheckInRepository checkInRepository,
            AccountabilityPartnershipRepository partnershipRepository,
            UserRepository userRepository,
            NotificationService notificationService) {

        this.progressRepository = progressRepository;
        this.checkInRepository = checkInRepository;
        this.partnershipRepository = partnershipRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
    }

    @Transactional
    public SharedCheckInResponse checkIn(Long partnershipId, String email) {
        User user = findUser(email);

        AccountabilityPartnership partnership =
                partnershipRepository.findByIdForUpdate(partnershipId)
                        .orElseThrow(() ->
                                new ResponseStatusException(HttpStatus.NOT_FOUND, "Partnership not found."));

        boolean isRequester = requireMembership(partnership, user);

        if (partnership.getStatus() != PartnershipStatus.ACCEPTED) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Partnership is not active."
            );
        }

        // Uses JVM default timezone to stay consistent with XpService and HomeService.
        // Limitation: partners in different timezones share the server's calendar day boundary.
        LocalDate today = LocalDate.now();

        PartnershipProgress progress =
                progressRepository.findByPartnershipId(partnershipId)
                        .orElseGet(() -> {
                            PartnershipProgress newProgress = new PartnershipProgress();
                            newProgress.setPartnership(partnership);
                            return newProgress;
                        });

        boolean isLegacyToday = today.equals(progress.getCheckInDate());
        boolean alreadyInLog = checkInRepository.existsByPartnershipIdAndUserIdAndCheckInDate(
                partnershipId, user.getId(), today);
        boolean alreadyInLegacy = isLegacyToday
                && (isRequester ? progress.isRequesterCheckedIn() : progress.isRecipientCheckedIn());

        if (alreadyInLog || alreadyInLegacy) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "You have already checked in today for this partnership."
            );
        }

        PartnershipCheckIn entry = new PartnershipCheckIn();
        entry.setPartnership(partnership);
        entry.setUser(user);
        entry.setCheckInDate(today);
        entry.setCheckedInAt(LocalDateTime.now());
        entry.setVerificationStatus(CheckInVerificationStatus.PENDING);
        checkInRepository.saveAndFlush(entry);

        List<PartnershipCheckIn> todayEntries =
                checkInRepository.findByPartnershipIdAndCheckInDate(partnershipId, today);

        boolean requesterCheckedIn = (isLegacyToday && progress.isRequesterCheckedIn()) || isRequester;
        boolean recipientCheckedIn = (isLegacyToday && progress.isRecipientCheckedIn()) || !isRequester;
        PartnershipCheckIn requesterRow = null;
        PartnershipCheckIn recipientRow = null;

        Long requesterId = partnership.getRequester().getId();
        for (PartnershipCheckIn row : todayEntries) {
            if (row.getUser().getId().equals(requesterId)) {
                requesterCheckedIn = true;
                requesterRow = row;
            } else {
                recipientCheckedIn = true;
                recipientRow = row;
            }
        }

        progress.setCheckInDate(today);
        progress.setRequesterCheckedIn(requesterCheckedIn);
        progress.setRecipientCheckedIn(recipientCheckedIn);

        int currentStreak = safeInt(progress.getCurrentStreak());
        int longestStreak = safeInt(progress.getLongestStreak());

        if (requesterCheckedIn && recipientCheckedIn && !today.equals(progress.getLastCheckInDate())) {
            LocalDate yesterday = today.minusDays(1);
            currentStreak = yesterday.equals(progress.getLastCheckInDate())
                    ? currentStreak + 1
                    : 1;
            if (currentStreak > longestStreak) {
                longestStreak = currentStreak;
            }
            progress.setCurrentStreak(currentStreak);
            progress.setLongestStreak(longestStreak);
            progress.setLastCheckInDate(today);
        } else {
            progress.setCurrentStreak(currentStreak);
            progress.setLongestStreak(longestStreak);
        }

        progressRepository.save(progress);

        PartnershipCheckIn viewerRow = isRequester ? requesterRow : recipientRow;
        PartnershipCheckIn partnerRow = isRequester ? recipientRow : requesterRow;

        return new SharedCheckInResponse(
                partnershipId,
                partnership.getStatus().name(),
                today,
                currentStreak,
                longestStreak,
                progress.getLastCheckInDate(),
                requesterCheckedIn,
                recipientCheckedIn,
                isRequester ? requesterCheckedIn : recipientCheckedIn,
                viewerRow == null ? null : viewerRow.getCheckedInAt(),
                isRequester ? recipientCheckedIn : requesterCheckedIn,
                partnerRow == null ? null : partnerRow.getCheckedInAt(),
                partnerRow == null ? null : partnerRow.getId(),
                partnerRow == null ? null : partnerRow.getVerificationStatus().name(),
                partnerRow == null ? null : partnerRow.getVerificationNote()
        );
    }

    @Transactional(readOnly = true)
    public SharedCheckInResponse getCheckInStatus(Long partnershipId, String email) {
        User user = findUser(email);

        AccountabilityPartnership partnership =
                partnershipRepository.findById(partnershipId)
                        .orElseThrow(() ->
                                new ResponseStatusException(HttpStatus.NOT_FOUND, "Partnership not found."));

        boolean isRequester = requireMembership(partnership, user);

        if (partnership.getStatus() != PartnershipStatus.ACCEPTED
                && partnership.getStatus() != PartnershipStatus.ENDED) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Partnership is not active."
            );
        }

        LocalDate today = LocalDate.now();
        PartnershipProgress progress =
                progressRepository.findByPartnershipId(partnershipId)
                        .orElse(null);

        List<PartnershipCheckIn> todayEntries =
                checkInRepository.findByPartnershipIdAndCheckInDate(partnershipId, today);

        boolean isLegacyToday = progress != null && today.equals(progress.getCheckInDate());
        boolean requesterCheckedIn = isLegacyToday && progress.isRequesterCheckedIn();
        boolean recipientCheckedIn = isLegacyToday && progress.isRecipientCheckedIn();
        PartnershipCheckIn requesterRow = null;
        PartnershipCheckIn recipientRow = null;

        Long requesterId = partnership.getRequester().getId();
        for (PartnershipCheckIn row : todayEntries) {
            if (row.getUser().getId().equals(requesterId)) {
                requesterCheckedIn = true;
                requesterRow = row;
            } else {
                recipientCheckedIn = true;
                recipientRow = row;
            }
        }

        int currentStreak = progress == null ? 0 : safeInt(progress.getCurrentStreak());
        int longestStreak = progress == null ? 0 : safeInt(progress.getLongestStreak());
        LocalDate lastCheckInDate = progress == null ? null : progress.getLastCheckInDate();

        if (partnership.getStatus() == PartnershipStatus.ACCEPTED
                && lastCheckInDate != null
                && lastCheckInDate.isBefore(today.minusDays(1))) {
            currentStreak = 0;
        }

        PartnershipCheckIn viewerRow = isRequester ? requesterRow : recipientRow;
        PartnershipCheckIn partnerRow = isRequester ? recipientRow : requesterRow;

        return new SharedCheckInResponse(
                partnershipId,
                partnership.getStatus().name(),
                today,
                currentStreak,
                longestStreak,
                lastCheckInDate,
                requesterCheckedIn,
                recipientCheckedIn,
                isRequester ? requesterCheckedIn : recipientCheckedIn,
                viewerRow == null ? null : viewerRow.getCheckedInAt(),
                isRequester ? recipientCheckedIn : requesterCheckedIn,
                partnerRow == null ? null : partnerRow.getCheckedInAt(),
                partnerRow == null ? null : partnerRow.getId(),
                partnerRow == null ? null : partnerRow.getVerificationStatus().name(),
                partnerRow == null ? null : partnerRow.getVerificationNote()
        );
    }

    @Transactional
    public SharedCheckInHistoryItemResponse reviewPartnerCheckIn(
            Long partnershipId,
            Long checkInId,
            String email,
            String rawAction,
            String rawNote) {

        User caller = findUser(email);

        AccountabilityPartnership partnership =
                partnershipRepository.findByIdForUpdate(partnershipId)
                        .orElseThrow(() ->
                                new ResponseStatusException(HttpStatus.NOT_FOUND, "Partnership not found."));

        boolean isRequester = requireMembership(partnership, caller);

        if (partnership.getStatus() != PartnershipStatus.ACCEPTED) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Only active partnership check-ins can be reviewed."
            );
        }

        PartnershipCheckIn target = checkInRepository.findByIdAndPartnershipId(checkInId, partnershipId)
                .orElseThrow(() ->
                        new ResponseStatusException(HttpStatus.NOT_FOUND, "Check-in record not found."));

        if (target.getUser().getId().equals(caller.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You can only confirm or question your partner's check-ins."
            );
        }

        CheckInVerificationStatus status = parseVerificationAction(rawAction);
        String cleanNote = rawNote == null || rawNote.isBlank() ? null : rawNote.trim();
        if (cleanNote != null && cleanNote.length() > 200) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Keep your note under 200 characters.");
        }

        target.setVerificationStatus(status);
        target.setVerifiedBy(caller);
        target.setVerifiedAt(LocalDateTime.now());
        target.setVerificationNote(cleanNote);
        checkInRepository.save(target);

        String message = status == CheckInVerificationStatus.CONFIRMED
                ? caller.getFullName() + " confirmed your check-in for " + target.getCheckInDate() + "."
                : caller.getFullName() + " asked a question about your check-in for " + target.getCheckInDate()
                        + (cleanNote != null ? ": " + cleanNote : ".");

        notificationService.createNotification(
                target.getUser(),
                NotificationType.STREAK,
                message,
                "/rewards#accountability-hub"
        );

        Long viewerId = isRequester
                ? partnership.getRequester().getId()
                : partnership.getRecipient().getId();
        List<PartnershipCheckIn> sameDay =
                checkInRepository.findByPartnershipIdAndCheckInDate(partnershipId, target.getCheckInDate());
        PartnershipCheckIn viewerRow = null;
        for (PartnershipCheckIn row : sameDay) {
            if (row.getUser().getId().equals(viewerId)) {
                viewerRow = row;
            }
        }

        return new SharedCheckInHistoryItemResponse(
                target.getCheckInDate(),
                viewerRow == null ? null : viewerRow.getId(),
                viewerRow != null,
                viewerRow == null ? null : viewerRow.getCheckedInAt(),
                viewerRow == null ? null : viewerRow.getVerificationStatus().name(),
                viewerRow == null ? null : viewerRow.getVerificationNote(),
                target.getId(),
                true,
                target.getCheckedInAt(),
                target.getVerificationStatus().name(),
                target.getVerificationNote()
        );
    }

    @Transactional(readOnly = true)
    public List<SharedCheckInHistoryItemResponse> getCheckInHistory(
            Long partnershipId,
            String email,
            int limit) {

        User user = findUser(email);

        AccountabilityPartnership partnership =
                partnershipRepository.findById(partnershipId)
                        .orElseThrow(() ->
                                new ResponseStatusException(HttpStatus.NOT_FOUND, "Partnership not found."));

        boolean isRequester = requireMembership(partnership, user);

        if (partnership.getStatus() != PartnershipStatus.ACCEPTED
                && partnership.getStatus() != PartnershipStatus.ENDED) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Partnership is not active."
            );
        }

        int clampedLimit = limit <= 0 ? DEFAULT_HISTORY_LIMIT : Math.min(limit, MAX_HISTORY_LIMIT);

        List<LocalDate> dates = checkInRepository.findDistinctDatesByPartnershipIdDesc(
                partnershipId,
                PageRequest.of(0, clampedLimit)
        );

        if (dates.isEmpty()) {
            return List.of();
        }

        List<PartnershipCheckIn> rows =
                checkInRepository.findByPartnershipIdAndCheckInDateInOrderByCheckInDateDescCheckedInAtAscIdAsc(
                        partnershipId,
                        dates
                );

        Map<LocalDate, DayAccumulator> byDate = new LinkedHashMap<>();
        for (LocalDate date : dates) {
            byDate.put(date, new DayAccumulator());
        }

        Long viewerId = isRequester
                ? partnership.getRequester().getId()
                : partnership.getRecipient().getId();

        for (PartnershipCheckIn row : rows) {
            DayAccumulator day = byDate.get(row.getCheckInDate());
            if (day == null) {
                continue;
            }
            if (row.getUser().getId().equals(viewerId)) {
                day.viewerCheckInId = row.getId();
                day.viewerCheckedIn = true;
                day.viewerCheckedInAt = row.getCheckedInAt();
                day.viewerVerificationStatus = row.getVerificationStatus().name();
                day.viewerVerificationNote = row.getVerificationNote();
            } else {
                day.partnerCheckInId = row.getId();
                day.partnerCheckedIn = true;
                day.partnerCheckedInAt = row.getCheckedInAt();
                day.partnerVerificationStatus = row.getVerificationStatus().name();
                day.partnerVerificationNote = row.getVerificationNote();
            }
        }

        List<SharedCheckInHistoryItemResponse> history = new ArrayList<>(byDate.size());
        for (Map.Entry<LocalDate, DayAccumulator> entry : byDate.entrySet()) {
            DayAccumulator day = entry.getValue();
            history.add(new SharedCheckInHistoryItemResponse(
                    entry.getKey(),
                    day.viewerCheckInId,
                    day.viewerCheckedIn,
                    day.viewerCheckedInAt,
                    day.viewerVerificationStatus,
                    day.viewerVerificationNote,
                    day.partnerCheckInId,
                    day.partnerCheckedIn,
                    day.partnerCheckedInAt,
                    day.partnerVerificationStatus,
                    day.partnerVerificationNote
            ));
        }
        return history;
    }

    private CheckInVerificationStatus parseVerificationAction(String rawAction) {
        if (rawAction == null || rawAction.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose CONFIRM or QUESTION.");
        }
        return switch (rawAction.trim().toUpperCase(Locale.ROOT)) {
            case "CONFIRM", "CONFIRMED" -> CheckInVerificationStatus.CONFIRMED;
            case "QUESTION", "QUESTIONED" -> CheckInVerificationStatus.QUESTIONED;
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose CONFIRM or QUESTION.");
        };
    }

    private User findUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));
    }

    private boolean requireMembership(AccountabilityPartnership partnership, User user) {
        boolean isRequester = partnership.getRequester().getId().equals(user.getId());
        boolean isRecipient = partnership.getRecipient().getId().equals(user.getId());
        if (!isRequester && !isRecipient) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You are not part of this partnership."
            );
        }
        return isRequester;
    }

    private int safeInt(Integer value) {
        return value == null ? 0 : value;
    }

    private static final class DayAccumulator {
        Long viewerCheckInId;
        boolean viewerCheckedIn;
        LocalDateTime viewerCheckedInAt;
        String viewerVerificationStatus;
        String viewerVerificationNote;
        Long partnerCheckInId;
        boolean partnerCheckedIn;
        LocalDateTime partnerCheckedInAt;
        String partnerVerificationStatus;
        String partnerVerificationNote;
    }
}
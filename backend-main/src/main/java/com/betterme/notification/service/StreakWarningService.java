package com.betterme.notification.service;

import com.betterme.rewards.repository.UserProgressRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;

@Service
public class StreakWarningService {
    private final UserProgressRepository progress;
    private final NotificationService notifications;
    public StreakWarningService(UserProgressRepository progress, NotificationService notifications) {
        this.progress = progress; this.notifications = notifications;
    }
    @Transactional
    public void warn(Long id, LocalDate today) {
        var p = progress.lockForWarning(id).orElse(null);
        if (p == null || p.getCurrentStreak() <= 0 || !today.minusDays(1).equals(p.getLastCheckInDate())
                || today.equals(p.getLastStreakWarningDate())) return;
        p.setLastStreakWarningDate(today);
        notifications.createNotification(p.getUser(), "STREAK", "Keep your " + p.getCurrentStreak()
                + "-day streak going. Check in before midnight to keep the flame alive!", "/rewards");
    }
}

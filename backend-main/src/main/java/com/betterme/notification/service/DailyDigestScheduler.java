package com.betterme.notification.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import com.betterme.goal.model.Goal;
import com.betterme.goal.repository.GoalRepository;
import com.betterme.notification.model.Notification;
import com.betterme.notification.model.NotificationType;
import com.betterme.notification.repository.NotificationRepository;
import com.betterme.user.User;
import com.betterme.user.UserRepository;

@Service
public class DailyDigestScheduler {

    private static final Logger log = LoggerFactory.getLogger(DailyDigestScheduler.class);

    private final UserRepository userRepository;
    private final GoalRepository goalRepository;
    private final NotificationRepository notificationRepository;
    private final NotificationService notificationService;
    private final NotificationEmailService emailService;

    public DailyDigestScheduler(UserRepository userRepository,
                                GoalRepository goalRepository,
                                NotificationRepository notificationRepository,
                                NotificationService notificationService,
                                NotificationEmailService emailService) {
        this.userRepository = userRepository;
        this.goalRepository = goalRepository;
        this.notificationRepository = notificationRepository;
        this.notificationService = notificationService;
        this.emailService = emailService;
    }

    @Scheduled(cron = "0 0 8 * * *")
    public void sendScheduledDailyDigests() {
        log.info("Running daily BetterMe email digest job.");
        for (User user : userRepository.findAll()) {
            sendDigestForUser(user);
        }
    }

    public String sendDigestForUser(User user) {
        Map<String, Boolean> emailPrefs = notificationService.getEmailEnabledMap(user.getId());

        List<Notification> unread = notificationRepository
                .findByUserIdAndReadFalseOrderByCreatedAtDesc(user.getId())
                .stream()
                .filter(n -> emailPrefs.getOrDefault(n.getType(), true))
                .toList();

        LocalDate today = LocalDate.now();
        LocalDate cutoff = today.plusDays(3);

        List<Goal> upcomingGoals = emailPrefs.getOrDefault(NotificationType.GOAL, true)
                ? goalRepository.findByUserId(user.getId())
                        .stream()
                        .filter(g -> g.getProgress() != null && g.getProgress() < 100)
                        .filter(g -> g.getDeadline() != null
                                && !g.getDeadline().isBefore(today)
                                && !g.getDeadline().isAfter(cutoff))
                        .toList()
                : List.of();

        if (unread.isEmpty() && upcomingGoals.isEmpty()) {
            return "Nothing to include in your digest right now (no unread alerts or goals due in 3 days).";
        }

        boolean sent = emailService.sendDailyDigest(user, unread, upcomingGoals);
        if (sent) {
            return "Daily digest sent to " + user.getEmail() + ".";
        }
        return "Could not send digest email. Check MAIL_USERNAME, MAIL_PASSWORD and MAIL_FROM in backend-main/.env.";
    }
}

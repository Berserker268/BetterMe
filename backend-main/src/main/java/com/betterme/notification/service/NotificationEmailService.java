package com.betterme.notification.service;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import com.betterme.goal.model.Goal;
import com.betterme.notification.model.Notification;
import com.betterme.notification.model.NotificationType;
import com.betterme.user.User;

@Service
public class NotificationEmailService {

    private static final Logger log = LoggerFactory.getLogger(NotificationEmailService.class);

    private final JavaMailSender mailSender;

    @Value("${app.base-url:http://localhost:8080}")
    private String baseUrl;

    @Value("${spring.mail.username:}")
    private String mailUsername;
    @Value("${app.mail.from:}")
    private String mailFrom;

    public NotificationEmailService(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    // Plain String args avoid touching lazy JPA entities on the background thread.
    @Async
    public void sendInstantAlertAsync(String recipientEmail,
                                      String fullName,
                                      String type,
                                      String message,
                                      String link) {
        if (!isMailConfigured()) {
            log.warn("Skipping instant email to {} because MAIL_USERNAME is not configured.", recipientEmail);
            return;
        }

        StringBuilder body = new StringBuilder();
        body.append("Hi ").append(fullName).append(",\n\n");
        body.append(message).append("\n");
        if (link != null && !link.isBlank()) {
            body.append("\nOpen in BetterMe: ").append(baseUrl).append(link).append("\n");
        }
        body.append("\nManage alerts: ").append(baseUrl).append("/notifications/preferences");

        sendPlainText(
                recipientEmail,
                "BetterMe Alert: " + NotificationType.label(type),
                body.toString()
        );
    }

    public boolean sendDailyDigest(User user,
                                   List<Notification> unreadNotifications,
                                   List<Goal> upcomingGoals) {
        if (!isMailConfigured()) {
            log.warn("Skipping daily digest for {} because MAIL_USERNAME is not configured.", user.getEmail());
            return false;
        }

        StringBuilder body = new StringBuilder();
        body.append("Hi ").append(user.getFullName()).append(",\n\n");
        body.append("Here is your BetterMe daily digest — be a little better than yesterday.\n\n");

        if (!unreadNotifications.isEmpty()) {
            body.append("UNREAD NOTIFICATIONS (").append(unreadNotifications.size()).append(")\n");
            for (Notification n : unreadNotifications) {
                body.append(" - [").append(n.getType()).append("] ").append(n.getMessage()).append("\n");
            }
            body.append("\n");
        }

        if (!upcomingGoals.isEmpty()) {
            body.append("UPCOMING GOAL DEADLINES (NEXT 3 DAYS)\n");
            for (Goal g : upcomingGoals) {
                body.append(" - ")
                        .append(g.getTitle())
                        .append(" (").append(g.getProgress()).append("% done, due ")
                        .append(g.getDeadline()).append(")\n");
            }
            body.append("\n");
        }

        body.append("View notifications: ").append(baseUrl).append("/notifications\n");
        body.append("Manage preferences: ").append(baseUrl).append("/notifications/preferences\n");

        return sendPlainText(user.getEmail(), "Your BetterMe Daily Digest", body.toString());
    }

    private boolean isMailConfigured() {
        return mailUsername != null && !mailUsername.isBlank() && mailFrom != null && !mailFrom.isBlank();
    }

    private boolean sendPlainText(String to, String subject, String body) {
        try {
            SimpleMailMessage msg = new SimpleMailMessage();
            msg.setFrom("BetterMe <" + mailFrom + ">");
            msg.setTo(to);
            msg.setSubject(subject);
            msg.setText(body);
            mailSender.send(msg);
            return true;
        } catch (Exception ex) {
            log.warn("Could not send notification email to {}: {}", to, ex.getMessage());
            return false;
        }
    }
}

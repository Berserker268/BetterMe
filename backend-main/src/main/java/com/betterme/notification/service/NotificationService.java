package com.betterme.notification.service;

import com.betterme.notification.dto.NotificationPreferenceView;
import com.betterme.notification.model.Notification;
import com.betterme.notification.model.NotificationPreference;
import com.betterme.notification.model.NotificationType;
import com.betterme.notification.repository.NotificationPreferenceRepository;
import com.betterme.notification.repository.NotificationRepository;
import com.betterme.user.User;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;

@Service
public class NotificationService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(NotificationService.class);

    private final NotificationRepository notificationRepository;
    private final NotificationPreferenceRepository preferenceRepository;
    private final NotificationStreamService streamService;
    private final NotificationEmailService emailService;

    public NotificationService(NotificationRepository notificationRepository,
                               NotificationPreferenceRepository preferenceRepository,
                               NotificationStreamService streamService,
                               NotificationEmailService emailService) {
        this.notificationRepository = notificationRepository;
        this.preferenceRepository = preferenceRepository;
        this.streamService = streamService;
        this.emailService = emailService;
    }

    // Shared entry point for all BetterMe modules — keep this exact signature.
    @Transactional
    public void createNotification(User user, String type, String message, String link) {
        if (user == null || user.getId() == null) {
            throw new IllegalArgumentException("Notification user is required");
        }
        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException("Notification message is required");
        }

        String normalizedType = NotificationType.normalize(type);
        String safeLink = validateInternalLink(link);
        String cleanMessage = message.trim();

        Optional<NotificationPreference> pref =
                preferenceRepository.findByUserIdAndType(user.getId(), normalizedType);

        boolean inAppEnabled = pref.map(NotificationPreference::isInAppEnabled).orElse(true);
        boolean emailEnabled = pref.map(NotificationPreference::isEmailEnabled).orElse(true);

        if (inAppEnabled) {
            Notification notification = new Notification();
            notification.setUser(user);
            notification.setType(normalizedType);
            notification.setMessage(cleanMessage);
            notification.setLink(safeLink);
            notification.setRead(false);

            Notification saved = notificationRepository.save(notification);
            long unreadCount = notificationRepository.countByUserIdAndReadFalse(user.getId());
            String recipient = user.getEmail();
            afterCommit(() -> streamService.sendNotification(recipient, saved, unreadCount));
        }

        if (emailEnabled) {
            String recipient = user.getEmail(), name = user.getFullName();
            afterCommit(() -> emailService.sendInstantAlertAsync(
                    recipient,
                    name,
                    normalizedType,
                    cleanMessage,
                    safeLink
            ));
        }
    }

    public List<Notification> getUserNotifications(Long userId) {
        return notificationRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }

    public long getUnreadCount(Long userId) {
        return notificationRepository.countByUserIdAndReadFalse(userId);
    }

    @Transactional
    public Notification markAsRead(Long notificationId, User user) {
        Notification notification = notificationRepository.findByIdAndUserId(notificationId, user.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification not found"));

        if (!notification.isRead()) {
            notification.setRead(true);
            notificationRepository.save(notification);
            long unreadCount = notificationRepository.countByUserIdAndReadFalse(user.getId());
            String recipient = user.getEmail();
            afterCommit(() -> streamService.sendUnreadCount(recipient, unreadCount));
        }

        return notification;
    }

    @Transactional
    public void markAllAsRead(User user) {
        List<Notification> unread = notificationRepository.findByUserIdAndReadFalseOrderByCreatedAtDesc(user.getId());
        if (unread.isEmpty()) {
            return;
        }
        for (Notification notification : unread) {
            notification.setRead(true);
        }
        notificationRepository.saveAll(unread);
        String recipient = user.getEmail();
        afterCommit(() -> streamService.sendUnreadCount(recipient, 0));
    }

    public List<NotificationPreferenceView> getPreferencesForUser(Long userId) {
        Map<String, NotificationPreference> existing = new HashMap<>();
        for (NotificationPreference pref : preferenceRepository.findByUserId(userId)) {
            existing.put(pref.getType(), pref);
        }

        List<NotificationPreferenceView> views = new ArrayList<>();
        for (String type : NotificationType.ALL) {
            NotificationPreference pref = existing.get(type);
            boolean inApp = pref == null || pref.isInAppEnabled();
            boolean email = pref == null || pref.isEmailEnabled();
            views.add(new NotificationPreferenceView(
                    type,
                    NotificationType.label(type),
                    NotificationType.description(type),
                    inApp,
                    email
            ));
        }
        return views;
    }

    public Map<String, Boolean> getEmailEnabledMap(Long userId) {
        Map<String, Boolean> map = new HashMap<>();
        for (String type : NotificationType.ALL) {
            map.put(type, true);
        }
        for (NotificationPreference pref : preferenceRepository.findByUserId(userId)) {
            map.put(pref.getType(), pref.isEmailEnabled());
        }
        return map;
    }

    @Transactional
    public void savePreferences(User user, Set<String> enabledInAppTypes, Set<String> enabledEmailTypes) {
        for (String type : NotificationType.ALL) {
            NotificationPreference pref = preferenceRepository
                    .findByUserIdAndType(user.getId(), type)
                    .orElseGet(() -> {
                        NotificationPreference created = new NotificationPreference();
                        created.setUser(user);
                        created.setType(type);
                        return created;
                    });

            pref.setInAppEnabled(enabledInAppTypes.contains(type));
            pref.setEmailEnabled(enabledEmailTypes.contains(type));
            preferenceRepository.save(pref);
        }
    }

    // Blocks external or protocol-relative redirects so notifications stay inside BetterMe.
    private void afterCommit(Runnable action) {
        if (org.springframework.transaction.support.TransactionSynchronizationManager.isSynchronizationActive()) {
            org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(
                new org.springframework.transaction.support.TransactionSynchronization() {
                    @Override public void afterCommit() {
                        try { action.run(); }
                        catch (Exception e) { log.warn("Notification delivery failed after commit", e); }
                    }
                });
        } else action.run();
    }

    public String validateInternalLink(String link) {
        if (link == null || link.isBlank()) {
            return null;
        }
        String trimmed = link.trim();
        if (!trimmed.startsWith("/") || trimmed.startsWith("//") || trimmed.startsWith("/\\")) {
            throw new IllegalArgumentException("Notification link must be an internal path starting with '/'");
        }
        return trimmed;
    }
}

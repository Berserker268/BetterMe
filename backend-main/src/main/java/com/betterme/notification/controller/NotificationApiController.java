package com.betterme.notification.controller;

import com.betterme.notification.service.NotificationService;
import com.betterme.notification.service.NotificationStreamService;
import com.betterme.user.User;
import com.betterme.user.UserRepository;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.Map;
import java.util.List;
import java.util.Set;
import com.betterme.notification.model.NotificationType;
import com.betterme.notification.dto.NotificationPreferenceView;
import com.betterme.notification.repository.NotificationRepository;
import com.betterme.notification.service.DailyDigestScheduler;
import org.springframework.web.bind.annotation.*;
import org.springframework.data.domain.PageRequest;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@RestController
@RequestMapping("/api/notifications")
public class NotificationApiController {

    private final NotificationService notificationService;
    private final NotificationStreamService streamService;
    private final UserRepository userRepository;
    private final NotificationRepository repository;
    private final DailyDigestScheduler digest;

    public NotificationApiController(NotificationService notificationService,
                                     NotificationStreamService streamService,
                                     UserRepository userRepository, NotificationRepository repository, DailyDigestScheduler digest) {
        this.notificationService = notificationService;
        this.streamService = streamService;
        this.userRepository = userRepository;
        this.repository = repository; this.digest = digest;
    }

    public record Item(Long id, String type, String message, String link, boolean read, java.time.LocalDateTime createdAt) {}
    public record Inbox(List<Item> items, boolean hasMore, long total, long unread) {}
    public record Preferences(Set<String> inAppTypes, Set<String> emailTypes) {}

    @GetMapping
    public Inbox inbox(Authentication auth, @RequestParam(name="filter", defaultValue="ALL") String filter,
                       @RequestParam(name="page", defaultValue="0") int page) {
        User user = getCurrentUser(auth);
        String type = filter.toUpperCase(java.util.Locale.ROOT);
        if (!type.equals("ALL") && !type.equals("UNREAD") && !NotificationType.ALL.contains(type))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a notification filter.");
        var result = repository.inbox(user.getId(), type.equals("ALL") || type.equals("UNREAD") ? "" : type,
                type.equals("UNREAD"), PageRequest.of(Math.max(0, page), 20));
        return new Inbox(result.stream().map(n -> new Item(n.getId(), n.getType(), n.getMessage(),
                n.getLink(), n.isRead(), n.getCreatedAt())).toList(), result.hasNext(), result.getTotalElements(),
                notificationService.getUnreadCount(user.getId()));
    }

    @PostMapping("/{id}/read")
    public Map<String, Long> read(Authentication auth, @PathVariable("id") Long id) {
        User user = getCurrentUser(auth); notificationService.markAsRead(id, user);
        return Map.of("count", notificationService.getUnreadCount(user.getId()));
    }

    @PostMapping("/read-all")
    public Map<String, Long> readAll(Authentication auth) {
        User user = getCurrentUser(auth); notificationService.markAllAsRead(user);
        return Map.of("count", notificationService.getUnreadCount(user.getId()));
    }

    @GetMapping("/preferences")
    public List<NotificationPreferenceView> preferences(Authentication auth) {
        return notificationService.getPreferencesForUser(getCurrentUser(auth).getId());
    }

    @PutMapping("/preferences")
    public Map<String, String> savePreferences(Authentication auth, @RequestBody Preferences input) {
        Set<String> inApp = input.inAppTypes() == null ? Set.of() : input.inAppTypes();
        Set<String> email = input.emailTypes() == null ? Set.of() : input.emailTypes();
        if (!NotificationType.ALL.containsAll(inApp) || !NotificationType.ALL.containsAll(email))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose valid notification categories.");
        notificationService.savePreferences(getCurrentUser(auth), inApp, email);
        return Map.of("message", "Notification preferences saved.");
    }

    @PostMapping("/digest")
    public Map<String, String> sendDigest(Authentication auth) {
        return Map.of("message", digest.sendDigestForUser(getCurrentUser(auth)));
    }

    @GetMapping("/unread-count")
    public Map<String, Long> unreadCount(Authentication authentication) {
        User user = getCurrentUser(authentication);
        return Map.of("count", notificationService.getUnreadCount(user.getId()));
    }

    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(Authentication authentication) {
        // Avoid JPA queries here so open-in-view does not hold a DB connection while SSE is open.
        return streamService.subscribe(authentication.getName());
    }

    private User getCurrentUser(Authentication authentication) {
        return userRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new RuntimeException("User not found"));
    }
}

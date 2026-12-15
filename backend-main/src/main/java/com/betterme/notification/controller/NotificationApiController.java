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

@RestController
@RequestMapping("/api/notifications")
public class NotificationApiController {

    private final NotificationService notificationService;
    private final NotificationStreamService streamService;
    private final UserRepository userRepository;

    public NotificationApiController(NotificationService notificationService,
                                     NotificationStreamService streamService,
                                     UserRepository userRepository) {
        this.notificationService = notificationService;
        this.streamService = streamService;
        this.userRepository = userRepository;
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
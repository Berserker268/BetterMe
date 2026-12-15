package com.betterme.notification.controller;

import java.util.List;
import java.util.Set;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.betterme.notification.model.Notification;
import com.betterme.notification.service.DailyDigestScheduler;
import com.betterme.notification.service.NotificationService;
import com.betterme.user.User;
import com.betterme.user.UserRepository;

@Controller
public class NotificationPageController {

    private final NotificationService notificationService;
    private final DailyDigestScheduler dailyDigestScheduler;
    private final UserRepository userRepository;

    public NotificationPageController(NotificationService notificationService,
                                      DailyDigestScheduler dailyDigestScheduler,
                                      UserRepository userRepository) {
        this.notificationService = notificationService;
        this.dailyDigestScheduler = dailyDigestScheduler;
        this.userRepository = userRepository;
    }

    @GetMapping("/notifications")
    public String notificationsPage(Authentication authentication, Model model) {
        User user = getCurrentUser(authentication);
        model.addAttribute("notifications", notificationService.getUserNotifications(user.getId()));
        model.addAttribute("unreadCount", notificationService.getUnreadCount(user.getId()));
        return "notifications";
    }

    @PostMapping("/notifications/{id}/read")
    public String markOneRead(@PathVariable Long id,
                              @RequestParam(name = "open", defaultValue = "false") boolean open,
                              Authentication authentication) {
        User user = getCurrentUser(authentication);
        Notification notification = notificationService.markAsRead(id, user);

        if (open && notification.getLink() != null && !notification.getLink().isBlank()) {
            String safeLink = notificationService.validateInternalLink(notification.getLink());
            if (safeLink != null) {
                return "redirect:" + safeLink;
            }
        }
        return "redirect:/notifications";
    }

    @PostMapping("/notifications/read-all")
    public String markAllRead(Authentication authentication, RedirectAttributes redirectAttributes) {
        User user = getCurrentUser(authentication);
        notificationService.markAllAsRead(user);
        redirectAttributes.addFlashAttribute("statusMessage", "All notifications marked as read.");
        return "redirect:/notifications";
    }

    @GetMapping("/notifications/preferences")
    public String preferencesPage(Authentication authentication, Model model) {
        User user = getCurrentUser(authentication);
        model.addAttribute("preferences", notificationService.getPreferencesForUser(user.getId()));
        return "notification-preferences";
    }

    @PostMapping("/notifications/preferences")
    public String savePreferences(@RequestParam(name = "inAppTypes", required = false) List<String> inAppTypes,
                                  @RequestParam(name = "emailTypes", required = false) List<String> emailTypes,
                                  Authentication authentication,
                                  RedirectAttributes redirectAttributes) {
        User user = getCurrentUser(authentication);
        Set<String> enabledInApp = inAppTypes == null ? Set.of() : Set.copyOf(inAppTypes);
        Set<String> enabledEmail = emailTypes == null ? Set.of() : Set.copyOf(emailTypes);

        notificationService.savePreferences(user, enabledInApp, enabledEmail);
        redirectAttributes.addFlashAttribute("statusMessage", "Notification preferences saved.");
        return "redirect:/notifications/preferences";
    }

    @PostMapping("/notifications/digest/test")
    public String sendTestDigest(Authentication authentication, RedirectAttributes redirectAttributes) {
        User user = getCurrentUser(authentication);
        String result = dailyDigestScheduler.sendDigestForUser(user);
        redirectAttributes.addFlashAttribute("statusMessage", result);
        return "redirect:/notifications";
    }

    private User getCurrentUser(Authentication authentication) {
        return userRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new RuntimeException("User not found"));
    }
}
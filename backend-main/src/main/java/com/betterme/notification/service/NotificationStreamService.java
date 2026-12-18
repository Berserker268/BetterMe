package com.betterme.notification.service;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.betterme.notification.model.Notification;

@Service
public class NotificationStreamService {

    private static final long STREAM_TIMEOUT_MS = 30L * 60 * 1000;

    // Keyed by normalized email so SSE subscribe() never touches the database or pins a Hikari connection.
    private final ConcurrentHashMap<String, CopyOnWriteArrayList<SseEmitter>> emitters =
            new ConcurrentHashMap<>();

    public SseEmitter subscribe(String userEmail) {
        String key = normalizeEmail(userEmail);
        SseEmitter emitter = new SseEmitter(STREAM_TIMEOUT_MS);
        emitters.computeIfAbsent(key, k -> new CopyOnWriteArrayList<>()).add(emitter);

        emitter.onCompletion(() -> remove(key, emitter));
        emitter.onTimeout(() -> remove(key, emitter));
        emitter.onError(ex -> remove(key, emitter));

        try {
            emitter.send(SseEmitter.event()
                    .name("connected")
                    .data(Map.of("status", "ok")));
        } catch (IOException ex) {
            remove(key, emitter);
        }

        return emitter;
    }

    public void sendNotification(String userEmail, Notification notification, long unreadCount) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("id", notification.getId());
        payload.put("type", notification.getType());
        payload.put("message", notification.getMessage());
        payload.put("link", notification.getLink());
        payload.put("unreadCount", unreadCount);

        broadcast(normalizeEmail(userEmail), "notification", payload);
    }

    public void sendUnreadCount(String userEmail, long unreadCount) {
        broadcast(normalizeEmail(userEmail), "unread-count", Map.of("count", unreadCount));
    }

    private void broadcast(String key, String eventName, Object data) {
        List<SseEmitter> userEmitters = emitters.get(key);
        if (userEmitters == null || userEmitters.isEmpty()) {
            return;
        }

        for (SseEmitter emitter : userEmitters) {
            try {
                emitter.send(SseEmitter.event().name(eventName).data(data));
            } catch (IOException ex) {
                remove(key, emitter);
            }
        }
    }

    private void remove(String key, SseEmitter emitter) {
        CopyOnWriteArrayList<SseEmitter> list = emitters.get(key);
        if (list != null) {
            list.remove(emitter);
            if (list.isEmpty()) {
                emitters.remove(key, list);
            }
        }
    }

    private String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase();
    }
}
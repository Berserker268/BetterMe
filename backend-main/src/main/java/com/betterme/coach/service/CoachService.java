package com.betterme.coach.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.betterme.coach.dto.CoachChatResponse;
import com.betterme.coach.dto.CoachGoalContext;
import com.betterme.coach.dto.CoachMessageView;
import com.betterme.coach.model.CoachMessage;
import com.betterme.coach.model.CoachPersona;
import com.betterme.coach.repository.CoachMessageRepository;
import com.betterme.goal.model.Goal;
import com.betterme.goal.model.GoalStatus;
import com.betterme.goal.repository.GoalRepository;
import com.betterme.user.User;
import com.betterme.user.UserRepository;

@Service
public class CoachService {

    private static final int MAX_GOAL_CONTEXT = 10;
    private static final int MAX_STORED_LENGTH = 2000;

    private final CoachMessageRepository coachMessageRepository;
    private final GoalRepository goalRepository;
    private final UserRepository userRepository;
    private final AiCoachClient aiCoachClient;

    public CoachService(CoachMessageRepository coachMessageRepository,
                        GoalRepository goalRepository,
                        UserRepository userRepository,
                        AiCoachClient aiCoachClient) {
        this.coachMessageRepository = coachMessageRepository;
        this.goalRepository = goalRepository;
        this.userRepository = userRepository;
        this.aiCoachClient = aiCoachClient;
    }

    @Transactional(readOnly = true)
    public List<CoachMessageView> getConversation(String email, CoachPersona persona) {
        User user = getUser(email);
        List<CoachMessage> recent = new ArrayList<>(
                coachMessageRepository.findTop50ByUserIdAndPersonaOrderByCreatedAtDescIdDesc(user.getId(), persona)
        );
        Collections.reverse(recent);
        return recent.stream().map(CoachMessageView::from).toList();
    }

    @Transactional(readOnly = true)
    public List<CoachGoalContext> getGoalContext(String email) {
        User user = getUser(email);
        return buildGoalContext(user.getId());
    }

    public CoachChatResponse chat(String email, CoachPersona persona, String rawMessage) {
        if (persona == null) {
            throw new IllegalArgumentException("Please choose a coach persona.");
        }
        String cleanedMessage = rawMessage != null ? rawMessage.trim() : "";
        if (cleanedMessage.isEmpty()) {
            throw new IllegalArgumentException("Please enter a message for your coach.");
        }
        if (cleanedMessage.length() > 1000) {
            throw new IllegalArgumentException("Message must be 1000 characters or fewer.");
        }

        User user = getUser(email);
        List<CoachGoalContext> goals = buildGoalContext(user.getId());

        List<CoachMessage> historyDesc = new ArrayList<>(
                coachMessageRepository.findTop10ByUserIdAndPersonaOrderByCreatedAtDescIdDesc(user.getId(), persona)
        );
        Collections.reverse(historyDesc);

        List<AiCoachClient.HistoryPayload> historyPayload = historyDesc.stream()
                .filter(m -> "user".equals(m.getRole()) || "assistant".equals(m.getRole()))
                .filter(m -> m.getContent() != null && !m.getContent().isBlank())
                .map(m -> new AiCoachClient.HistoryPayload(
                        m.getRole(),
                        truncate(m.getContent().trim(), MAX_STORED_LENGTH)
                ))
                .toList();

        // Call external AI service outside any DB transaction so connections are never held open during HTTP I/O.
        String replyText = truncate(
                aiCoachClient.requestReply(persona, cleanedMessage, historyPayload, goals),
                MAX_STORED_LENGTH
        );

        return saveExchange(user, persona, cleanedMessage, replyText);
    }

    @Transactional
    protected CoachChatResponse saveExchange(User user,
                                             CoachPersona persona,
                                             String userText,
                                             String assistantText) {
        LocalDateTime now = LocalDateTime.now();

        CoachMessage userMsg = new CoachMessage(user, persona, "user", userText);
        userMsg.setCreatedAt(now);
        CoachMessage savedUser = coachMessageRepository.save(userMsg);

        CoachMessage assistantMsg = new CoachMessage(user, persona, "assistant", assistantText);
        assistantMsg.setCreatedAt(now.plusNanos(1_000_000));
        CoachMessage savedAssistant = coachMessageRepository.save(assistantMsg);

        return new CoachChatResponse(
                persona.name(),
                CoachMessageView.from(savedUser),
                CoachMessageView.from(savedAssistant)
        );
    }

    @Transactional
    public void clearConversation(String email, CoachPersona persona) {
        User user = getUser(email);
        coachMessageRepository.deleteByUserIdAndPersona(user.getId(), persona);
    }

    private List<CoachGoalContext> buildGoalContext(Long userId) {
        List<Goal> goals = goalRepository.findByUserId(userId);
        return goals.stream()
                .sorted(Comparator
                        .comparingInt((Goal g) -> g.getStatus() == GoalStatus.COMPLETED ? 1 : 0)
                        .thenComparing(Goal::getProgress, Comparator.nullsLast(Comparator.naturalOrder())))
                .limit(MAX_GOAL_CONTEXT)
                .map(g -> new CoachGoalContext(
                        truncate(nonBlankOrDefault(g.getTitle(), "Untitled goal"), 200),
                        g.getDescription() != null && !g.getDescription().isBlank()
                                ? truncate(g.getDescription().trim(), 1000)
                                : null,
                        clampProgress(g.getProgress()),
                        g.getStatus() != null ? truncate(g.getStatus().name(), 50) : null,
                        g.getDeadline() != null ? truncate(g.getDeadline().toString(), 50) : null
                ))
                .toList();
    }

    private User getUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
    }

    private static int clampProgress(Integer progress) {
        if (progress == null) {
            return 0;
        }
        return Math.max(0, Math.min(100, progress));
    }

    private static String nonBlankOrDefault(String value, String fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        return value.trim();
    }

    private static String truncate(String value, int maxLen) {
        if (value == null || value.length() <= maxLen) {
            return value;
        }
        return value.substring(0, maxLen);
    }
}
package com.betterme.coach;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import org.mockito.Mock;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import org.mockito.junit.jupiter.MockitoExtension;

import com.betterme.coach.dto.CoachChatResponse;
import com.betterme.coach.dto.CoachGoalContext;
import com.betterme.coach.model.CoachMessage;
import com.betterme.coach.model.CoachPersona;
import com.betterme.coach.repository.CoachMessageRepository;
import com.betterme.coach.service.AiCoachClient;
import com.betterme.coach.service.CoachService;
import com.betterme.coach.service.CoachUnavailableException;
import com.betterme.goal.model.Goal;
import com.betterme.goal.model.GoalStatus;
import com.betterme.goal.repository.GoalRepository;
import com.betterme.user.User;
import com.betterme.user.UserRepository;

@ExtendWith(MockitoExtension.class)
class CoachServiceTest {

    @Mock
    private CoachMessageRepository coachMessageRepository;
    @Mock
    private GoalRepository goalRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private AiCoachClient aiCoachClient;

    private CoachService coachService;
    private User user;

    @BeforeEach
    void setUp() {
        coachService = new CoachService(
                coachMessageRepository,
                goalRepository,
                userRepository,
                aiCoachClient
        );
        user = mock(User.class);
        lenient().when(user.getId()).thenReturn(42L);
    }

    @Test
    @SuppressWarnings("unchecked")
    void chat_prioritizesIncompleteGoalsOrdersHistoryAndSavesBothMessages() {
        when(userRepository.findByEmail("student@example.com")).thenReturn(Optional.of(user));

        Goal completed = new Goal();
        completed.setTitle("Old finished goal");
        completed.setProgress(100);
        completed.setStatus(GoalStatus.COMPLETED);

        Goal active = new Goal();
        active.setTitle("Finish Spring Boot project");
        active.setDescription("Complete Task 3 tests");
        active.setProgress(40);
        active.setStatus(GoalStatus.IN_PROGRESS);

        when(goalRepository.findByUserId(42L)).thenReturn(List.of(completed, active));

        // Repository returns newest-first; service must reverse to chronological order.
        CoachMessage newerAssistant = new CoachMessage(user, CoachPersona.TRAINER, "assistant", "Start with 10 minutes.");
        newerAssistant.setCreatedAt(LocalDateTime.of(2027, 1, 1, 10, 1));
        CoachMessage olderUser = new CoachMessage(user, CoachPersona.TRAINER, "user", "I feel stuck.");
        olderUser.setCreatedAt(LocalDateTime.of(2027, 1, 1, 10, 0));

        when(coachMessageRepository.findTop10ByUserIdAndPersonaOrderByCreatedAtDescIdDesc(42L, CoachPersona.TRAINER))
                .thenReturn(List.of(newerAssistant, olderUser));

        when(aiCoachClient.requestReply(eq(CoachPersona.TRAINER), eq("Ready for step two"), anyList(), anyList()))
                .thenReturn("Open your IDE and write one test now.");

        when(coachMessageRepository.save(any(CoachMessage.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        CoachChatResponse response = coachService.chat("student@example.com", CoachPersona.TRAINER, "  Ready for step two  ");

        assertEquals("TRAINER", response.persona());
        assertEquals("user", response.userMessage().role());
        assertEquals("Ready for step two", response.userMessage().content());
        assertEquals("assistant", response.assistantMessage().role());
        assertEquals("Open your IDE and write one test now.", response.assistantMessage().content());

        ArgumentCaptor<List<AiCoachClient.HistoryPayload>> historyCaptor = ArgumentCaptor.forClass(List.class);
        ArgumentCaptor<List<CoachGoalContext>> goalsCaptor = ArgumentCaptor.forClass(List.class);
        verify(aiCoachClient).requestReply(eq(CoachPersona.TRAINER), eq("Ready for step two"), historyCaptor.capture(), goalsCaptor.capture());

        List<AiCoachClient.HistoryPayload> sentHistory = historyCaptor.getValue();
        assertEquals(2, sentHistory.size());
        assertEquals("user", sentHistory.get(0).role());
        assertEquals("assistant", sentHistory.get(1).role());

        List<CoachGoalContext> sentGoals = goalsCaptor.getValue();
        assertEquals(2, sentGoals.size());
        assertEquals("Finish Spring Boot project", sentGoals.get(0).title());
        assertEquals("Old finished goal", sentGoals.get(1).title());

        verify(coachMessageRepository, times(2)).save(any(CoachMessage.class));
    }

    @Test
    void chat_doesNotPersistAnythingWhenAiServiceFails() {
        when(userRepository.findByEmail("student@example.com")).thenReturn(Optional.of(user));
        when(goalRepository.findByUserId(42L)).thenReturn(List.of());
        when(coachMessageRepository.findTop10ByUserIdAndPersonaOrderByCreatedAtDescIdDesc(42L, CoachPersona.ADVISOR))
                .thenReturn(List.of());
        when(aiCoachClient.requestReply(eq(CoachPersona.ADVISOR), anyString(), anyList(), anyList()))
                .thenThrow(new CoachUnavailableException("Service unavailable"));

        assertThrows(
                CoachUnavailableException.class,
                () -> coachService.chat("student@example.com", CoachPersona.ADVISOR, "Help me plan today")
        );

        verify(coachMessageRepository, never()).save(any());
    }

    @Test
    void chat_rejectsBlankMessageBeforeCallingUpstream() {
        assertThrows(
                IllegalArgumentException.class,
                () -> coachService.chat("student@example.com", CoachPersona.MONK, "    ")
        );

        verifyNoInteractions(aiCoachClient, coachMessageRepository, goalRepository);
    }

    @Test
    void clearConversation_deletesOnlySelectedPersona() {
        when(userRepository.findByEmail("student@example.com")).thenReturn(Optional.of(user));

        coachService.clearConversation("student@example.com", CoachPersona.MONK);

        verify(coachMessageRepository).deleteByUserIdAndPersona(42L, CoachPersona.MONK);
    }
}
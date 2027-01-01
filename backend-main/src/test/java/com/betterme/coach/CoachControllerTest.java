package com.betterme.coach;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.validation.BindingResult;
import org.springframework.validation.ObjectError;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import com.betterme.coach.controller.CoachController;
import com.betterme.coach.dto.CoachChatRequest;
import com.betterme.coach.dto.CoachChatResponse;
import com.betterme.coach.dto.CoachMessageView;
import com.betterme.coach.model.CoachPersona;
import com.betterme.coach.service.CoachService;
import com.betterme.coach.service.CoachUnavailableException;

@ExtendWith(MockitoExtension.class)
class CoachControllerTest {

    @Mock
    private CoachService coachService;
    @Mock
    private Authentication authentication;
    @Mock
    private BindingResult bindingResult;

    private CoachController controller;

    @BeforeEach
    void setUp() {
        controller = new CoachController(coachService);
        lenient().when(authentication.getName()).thenReturn("student@example.com");
    }

    @Test
    void chat_returns200WhenCoachReplies() {
        CoachChatRequest request = new CoachChatRequest();
        request.setPersona(CoachPersona.TRAINER);
        request.setMessage("Help me focus");

        CoachChatResponse payload = new CoachChatResponse(
                "TRAINER",
                new CoachMessageView(1L, "user", "Help me focus", "Jan 1, 10:00 PM"),
                new CoachMessageView(2L, "assistant", "Set a 15-minute timer right now.", "Jan 1, 10:00 PM")
        );
        when(bindingResult.hasErrors()).thenReturn(false);
        when(coachService.chat("student@example.com", CoachPersona.TRAINER, "Help me focus"))
                .thenReturn(payload);

        ResponseEntity<?> response = controller.chat(request, bindingResult, authentication);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(payload, response.getBody());
    }

    @Test
    void chat_returns400WhenValidationFails() {
        CoachChatRequest request = new CoachChatRequest();
        when(bindingResult.hasErrors()).thenReturn(true);
        when(bindingResult.getAllErrors())
                .thenReturn(List.of(new ObjectError("request", "Please enter a message for your coach.")));

        ResponseEntity<?> response = controller.chat(request, bindingResult, authentication);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals(Map.of("error", "Please enter a message for your coach."), response.getBody());
        verifyNoInteractions(coachService);
    }

    @Test
    void chat_returns503WhenAiServiceIsUnavailable() {
        CoachChatRequest request = new CoachChatRequest();
        request.setPersona(CoachPersona.ADVISOR);
        request.setMessage("Plan my evening");

        when(bindingResult.hasErrors()).thenReturn(false);
        when(coachService.chat("student@example.com", CoachPersona.ADVISOR, "Plan my evening"))
                .thenThrow(new CoachUnavailableException("Your coach is temporarily unavailable."));

        ResponseEntity<?> response = controller.chat(request, bindingResult, authentication);

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
        assertEquals(Map.of("error", "Your coach is temporarily unavailable."), response.getBody());
    }

    @Test
    void clearConversation_redirectsToSamePersona() {
        RedirectAttributesModelMap redirectAttributes = new RedirectAttributesModelMap();

        String view = controller.clearConversation("monk", authentication, redirectAttributes);

        verify(coachService).clearConversation("student@example.com", CoachPersona.MONK);
        assertEquals("redirect:/coach?persona=MONK", view);
        assertTrue(redirectAttributes.getFlashAttributes().containsKey("statusMessage"));
    }
}
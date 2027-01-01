package com.betterme.coach.controller;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.betterme.coach.dto.CoachChatRequest;
import com.betterme.coach.dto.CoachChatResponse;
import com.betterme.coach.model.CoachPersona;
import com.betterme.coach.service.CoachService;
import com.betterme.coach.service.CoachUnavailableException;

import jakarta.validation.Valid;

@Controller
@RequestMapping("/coach")
public class CoachController {

    private final CoachService coachService;

    public CoachController(CoachService coachService) {
        this.coachService = coachService;
    }

    @GetMapping
    public String coachPage(@RequestParam(name = "persona", required = false) String personaParam,
                            Authentication authentication,
                            Model model) {
        String email = authentication.getName();
        CoachPersona activePersona = CoachPersona.fromParam(personaParam);

        model.addAttribute("personas", CoachPersona.values());
        model.addAttribute("activePersona", activePersona);
        model.addAttribute("messages", coachService.getConversation(email, activePersona));
        model.addAttribute("goals", coachService.getGoalContext(email));
        return "coach";
    }

    @PostMapping("/chat")
    @ResponseBody
    public ResponseEntity<?> chat(@Valid @RequestBody CoachChatRequest request,
                                  BindingResult bindingResult,
                                  Authentication authentication) {
        if (bindingResult.hasErrors()) {
            String error = bindingResult.getAllErrors().get(0).getDefaultMessage();
            return ResponseEntity.badRequest().body(Map.of("error", error));
        }

        try {
            CoachChatResponse response = coachService.chat(
                    authentication.getName(),
                    request.getPersona(),
                    request.getMessage()
            );
            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        } catch (CoachUnavailableException ex) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of("error", ex.getMessage()));
        }
    }

    @PostMapping("/clear")
    public String clearConversation(@RequestParam(name = "persona", required = false) String personaParam,
                                    Authentication authentication,
                                    RedirectAttributes redirectAttributes) {
        CoachPersona persona = CoachPersona.fromParam(personaParam);
        coachService.clearConversation(authentication.getName(), persona);
        redirectAttributes.addFlashAttribute("statusMessage", "Started a fresh conversation with " + persona.getDisplayName() + ".");
        return "redirect:/coach?persona=" + persona.name();
    }
}
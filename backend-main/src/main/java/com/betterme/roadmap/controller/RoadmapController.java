package com.betterme.roadmap.controller;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.betterme.roadmap.dto.RoadmapForm;
import com.betterme.roadmap.dto.RoadmapStepForm;
import com.betterme.roadmap.service.RoadmapService;

import jakarta.validation.Valid;

@Controller
@RequestMapping("/roadmaps")
public class RoadmapController {

    private final RoadmapService roadmapService;

    public RoadmapController(RoadmapService roadmapService) {
        this.roadmapService = roadmapService;
    }

    @GetMapping
    public String listRoadmaps(Authentication authentication, Model model) {
        String email = authentication.getName();
        model.addAttribute("roadmaps", roadmapService.getUserRoadmaps(email));
        model.addAttribute("goals", roadmapService.getUserGoalsForLinking(email));
        if (!model.containsAttribute("roadmapForm")) {
            model.addAttribute("roadmapForm", new RoadmapForm());
        }
        return "roadmaps";
    }

    @PostMapping("/create")
    public String createRoadmap(@Valid @ModelAttribute("roadmapForm") RoadmapForm form,
                                BindingResult result,
                                Authentication authentication,
                                Model model,
                                RedirectAttributes redirectAttributes) {
        String email = authentication.getName();
        if (result.hasErrors()) {
            model.addAttribute("roadmaps", roadmapService.getUserRoadmaps(email));
            model.addAttribute("goals", roadmapService.getUserGoalsForLinking(email));
            return "roadmaps";
        }

        try {
            Long id = roadmapService.createRoadmap(form, email);
            return "redirect:/roadmaps/" + id;
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/roadmaps";
        }
    }

    @GetMapping("/{id}")
    public String viewRoadmap(@PathVariable Long id,
                              Authentication authentication,
                              Model model,
                              RedirectAttributes redirectAttributes) {
        try {
            model.addAttribute("roadmap", roadmapService.getRoadmapDetail(id, authentication.getName()));
            if (!model.containsAttribute("stepForm")) {
                model.addAttribute("stepForm", new RoadmapStepForm());
            }
            return "roadmap-detail";
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/roadmaps";
        }
    }

    @PostMapping("/{id}/steps/add")
    public String addStep(@PathVariable Long id,
                          @Valid @ModelAttribute("stepForm") RoadmapStepForm form,
                          BindingResult result,
                          Authentication authentication,
                          Model model,
                          RedirectAttributes redirectAttributes) {
        String email = authentication.getName();
        if (result.hasErrors()) {
            try {
                model.addAttribute("roadmap", roadmapService.getRoadmapDetail(id, email));
                return "roadmap-detail";
            } catch (IllegalArgumentException ex) {
                redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
                return "redirect:/roadmaps";
            }
        }

        try {
            roadmapService.addStep(id, form, email);
            return "redirect:/roadmaps/" + id;
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/roadmaps/" + id;
        }
    }

    @PostMapping("/steps/{stepId}/toggle")
    public String toggleStep(@PathVariable Long stepId,
                             Authentication authentication,
                             RedirectAttributes redirectAttributes) {
        try {
            Long roadmapId = roadmapService.toggleStep(stepId, authentication.getName());
            return "redirect:/roadmaps/" + roadmapId;
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/roadmaps";
        }
    }

    @PostMapping("/steps/{stepId}/move")
    public String moveStep(@PathVariable Long stepId,
                           @RequestParam String dir,
                           Authentication authentication,
                           RedirectAttributes redirectAttributes) {
        try {
            Long roadmapId = roadmapService.moveStep(stepId, dir, authentication.getName());
            return "redirect:/roadmaps/" + roadmapId;
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/roadmaps";
        }
    }

    @PostMapping("/steps/{stepId}/edit")
    public String editStep(@PathVariable Long stepId,
                           @Valid @ModelAttribute RoadmapStepForm form,
                           BindingResult result,
                           Authentication authentication,
                           RedirectAttributes redirectAttributes) {
        String email = authentication.getName();
        if (result.hasErrors()) {
            String message = result.getAllErrors().get(0).getDefaultMessage();
            redirectAttributes.addFlashAttribute("errorMessage", message);
            try {
                Long roadmapId = roadmapService.findRoadmapIdForStep(stepId, email);
                return "redirect:/roadmaps/" + roadmapId;
            } catch (IllegalArgumentException ex) {
                return "redirect:/roadmaps";
            }
        }

        try {
            Long roadmapId = roadmapService.editStep(stepId, form, email);
            return "redirect:/roadmaps/" + roadmapId;
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            try {
                Long roadmapId = roadmapService.findRoadmapIdForStep(stepId, email);
                return "redirect:/roadmaps/" + roadmapId;
            } catch (IllegalArgumentException notFound) {
                return "redirect:/roadmaps";
            }
        }
    }

    @PostMapping("/steps/{stepId}/delete")
    public String deleteStep(@PathVariable Long stepId,
                             Authentication authentication,
                             RedirectAttributes redirectAttributes) {
        try {
            Long roadmapId = roadmapService.deleteStep(stepId, authentication.getName());
            return "redirect:/roadmaps/" + roadmapId;
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/roadmaps";
        }
    }

    @PostMapping("/{id}/delete")
    public String deleteRoadmap(@PathVariable Long id,
                                Authentication authentication,
                                RedirectAttributes redirectAttributes) {
        try {
            roadmapService.deleteRoadmap(id, authentication.getName());
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/roadmaps";
    }
}
package com.betterme.pet.controller;

import com.betterme.pet.service.VirtualPetService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class PetPageController {

    private final VirtualPetService petService;

    public PetPageController(VirtualPetService petService) {
        this.petService = petService;
    }

    @GetMapping("/pet")
    public String page(Authentication authentication, Model model) {
        model.addAttribute("pet", petService.getPet(authentication.getName()));
        return "pet";
    }
}

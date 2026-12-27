package com.betterme.pet.controller;

import com.betterme.pet.dto.PetInteractRequest;
import com.betterme.pet.dto.PetRenameRequest;
import com.betterme.pet.dto.PetResponse;
import com.betterme.pet.service.VirtualPetService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/pet")
public class PetApiController {

    private final VirtualPetService petService;

    public PetApiController(VirtualPetService petService) {
        this.petService = petService;
    }

    @GetMapping
    public ResponseEntity<PetResponse> getMyPet(Authentication authentication) {
        return ResponseEntity.ok(petService.getPet(authentication.getName()));
    }

    @PutMapping("/name")
    public ResponseEntity<PetResponse> renameMyPet(
            @Valid @RequestBody PetRenameRequest request,
            Authentication authentication) {

        return ResponseEntity.ok(
                petService.renamePet(authentication.getName(), request.getName())
        );
    }

    @PostMapping("/interact")
    public ResponseEntity<PetResponse> interactWithMyPet(
            @Valid @RequestBody PetInteractRequest request,
            Authentication authentication) {

        return ResponseEntity.ok(
                petService.interact(authentication.getName(), request.getType())
        );
    }
}

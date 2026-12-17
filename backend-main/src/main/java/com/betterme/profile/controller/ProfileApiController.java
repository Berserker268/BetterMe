package com.betterme.profile.controller;

import com.betterme.profile.dto.ProfileViews.Details;
import com.betterme.profile.service.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.util.Map;

@RestController
@RequestMapping("/profile/api")
public class ProfileApiController {
    private final ProfileService profiles;
    private final ProfileImageService images;
    public ProfileApiController(ProfileService profiles, ProfileImageService images) { this.profiles = profiles; this.images = images; }
    public record EditInput(String name, String bio) {}

    @PostMapping("/details")
    public Details edit(Authentication auth, @RequestBody EditInput input) {
        return profiles.update(auth.getName(), input.name(), input.bio());
    }

    @PostMapping(value = "/photo", consumes = "multipart/form-data")
    public Map<String, String> photo(Authentication auth, @RequestParam("photo") MultipartFile file) {
        byte[] photo = images.prepare(file);
        return Map.of("url", profiles.savePhoto(auth.getName(), photo));
    }
}

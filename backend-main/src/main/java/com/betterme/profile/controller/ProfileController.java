package com.betterme.profile.controller;

import com.betterme.profile.service.ProfileService;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
public class ProfileController {
    private final ProfileService profiles;
    public ProfileController(ProfileService profiles) { this.profiles = profiles; }

    @GetMapping("/profile")
    public String profile(Authentication auth, Model model) {
        model.addAttribute("profile", profiles.page(auth.getName()));
        return "profile";
    }

    @GetMapping("/profile/photo")
    @ResponseBody
    public ResponseEntity<byte[]> photo(Authentication auth) {
        return ResponseEntity.ok().contentType(MediaType.IMAGE_JPEG).cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options", "nosniff").body(profiles.photo(auth.getName()));
    }

    @GetMapping("/profile/{userId}/photo")
    @ResponseBody
    public ResponseEntity<byte[]> personPhoto(Authentication auth, @PathVariable("userId") Long userId) {
        return ResponseEntity.ok().contentType(MediaType.IMAGE_JPEG).cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options", "nosniff").body(profiles.photoFor(userId));
    }
}

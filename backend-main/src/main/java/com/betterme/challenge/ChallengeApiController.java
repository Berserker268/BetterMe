package com.betterme.challenge;

import com.betterme.social.service.SocialImageService;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import java.util.*;
import static com.betterme.challenge.ChallengeViews.*;

@RestController
@RequestMapping("/challenges/api")
public class ChallengeApiController {
    private final ChallengeService challenges;
    private final SocialImageService images;
    private final ChallengeStreamService streams;
    public ChallengeApiController(ChallengeService challenges, SocialImageService images, ChallengeStreamService streams) {
        this.challenges = challenges; this.images = images; this.streams = streams;
    }
    @GetMapping public List<Summary> list(Authentication auth) { return challenges.list(auth.getName()); }
    @GetMapping("/options") public Map<String, Object> options() {
        return Map.of("today", challenges.today(), "timezone", challenges.timezone());
    }
    @PostMapping public Detail create(Authentication auth, @Valid @RequestBody Create input) {
        return challenges.create(auth.getName(), input);
    }
    @GetMapping("/{id}") public Detail detail(Authentication auth, @PathVariable Long id) { return challenges.detail(auth.getName(), id); }
    @DeleteMapping("/{id}") public Map<String, String> delete(Authentication auth, @PathVariable Long id) {
        challenges.delete(auth.getName(), id); return Map.of("message", "Challenge deleted.");
    }
    @PostMapping("/{id}/check-ins/{checkInId}/approve")
    public Detail approve(Authentication auth, @PathVariable Long id, @PathVariable Long checkInId) {
        return challenges.approve(auth.getName(), id, checkInId);
    }
    @PostMapping("/{id}/invitations") public Map<String, String> invite(Authentication auth, @PathVariable Long id, @Valid @RequestBody Invite input) {
        challenges.invite(auth.getName(), id, input.friendIds()); return Map.of("message", "Invitations sent.");
    }
    @PostMapping("/{id}/respond") public Map<String, String> respond(Authentication auth, @PathVariable Long id, @Valid @RequestBody Respond input) {
        challenges.respond(auth.getName(), id, input.accept()); return Map.of("message", input.accept() ? "You joined the challenge." : "Invitation declined.");
    }
    @PostMapping(value = "/{id}/check-ins", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Detail checkIn(Authentication auth, @PathVariable Long id, @RequestParam(defaultValue = "") String note,
                          @RequestParam(required = false) MultipartFile photo) {
        return challenges.checkIn(auth.getName(), id, note, images.prepare(photo));
    }
    @GetMapping("/{id}/check-ins/{checkInId}/photo")
    public ResponseEntity<byte[]> photo(Authentication auth, @PathVariable Long id, @PathVariable Long checkInId) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).contentType(MediaType.IMAGE_JPEG)
                .header("X-Content-Type-Options", "nosniff").body(challenges.photo(auth.getName(), id, checkInId));
    }
    @GetMapping(value = "/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<SseEmitter> events(Authentication auth, HttpSession session) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).header("X-Accel-Buffering", "no")
                .body(streams.connect(challenges.user(auth.getName()).getId(), session));
    }
}

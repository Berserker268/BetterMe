package com.betterme.rewards.controller;
import com.betterme.rewards.dto.XpTransactionResponse;
import com.betterme.rewards.dto.UserProgressResponse;
import com.betterme.rewards.dto.BadgeResponse;
import com.betterme.rewards.service.BadgeService;
import com.betterme.rewards.service.XpService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.betterme.rewards.dto.PartnershipRequest;
import com.betterme.rewards.service.AccountabilityService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import com.betterme.rewards.dto.PartnershipResponse;
import com.betterme.rewards.dto.PartnershipDecisionRequest;
import org.springframework.web.bind.annotation.PathVariable;
import com.betterme.rewards.dto.ActivePartnershipResponse;
import com.betterme.rewards.service.SharedCheckInService;
import com.betterme.rewards.dto.SharedCheckInResponse;
import org.springframework.web.bind.annotation.DeleteMapping;
import java.util.List;
@RestController
@RequestMapping("/api/rewards")
public class RewardsController {

    private final XpService xpService;
    private final BadgeService badgeService;
    private final AccountabilityService accountabilityService;
    private final SharedCheckInService sharedCheckInService;
    public RewardsController(XpService xpService, BadgeService badgeService, AccountabilityService accountabilityService, SharedCheckInService sharedCheckInService) {
        this.xpService = xpService;
        this.badgeService = badgeService;
        this.accountabilityService = accountabilityService;
        this.sharedCheckInService = sharedCheckInService;
    }

    @GetMapping("/me")
    public ResponseEntity<UserProgressResponse> getMyProgress(Authentication authentication) {
        return ResponseEntity.ok(xpService.getUserProgress(authentication.getName()));
    }
    @GetMapping("/badges/catalog")
    public List<com.betterme.rewards.dto.BadgeView> badgeCatalog(Authentication auth) {
        return badgeService.catalog(auth.getName());
    }
    @PostMapping("/check-in")
public ResponseEntity<String> dailyCheckIn(
        Authentication authentication) {

    xpService.recordDailyCheckIn(authentication.getName());

    return ResponseEntity.ok(
            "Daily check-in recorded successfully."
    );
}
    @GetMapping("/badges")
public ResponseEntity<List<BadgeResponse>> getMyBadges(
        Authentication authentication) {

    return ResponseEntity.ok(
            badgeService.getEarnedBadges(authentication.getName())
    );
}
@GetMapping("/history")
public ResponseEntity<List<XpTransactionResponse>> getMyXpHistory(
        Authentication authentication) {

    return ResponseEntity.ok(
            xpService.getXpHistory(authentication.getName())
    );
}
@PostMapping("/partnerships/invite")
public ResponseEntity<String> sendPartnershipInvitation(
        @RequestBody PartnershipRequest request,
        Authentication authentication) {

    accountabilityService.sendInvitation(
            authentication.getName(),
            request.getRecipientEmail()
    );

    return ResponseEntity.ok(
            "Accountability invitation sent successfully."
    );
}
@GetMapping("/partnerships/invitations")
public ResponseEntity<List<PartnershipResponse>> getPendingInvitations(
        Authentication authentication) {

    return ResponseEntity.ok(
            accountabilityService.getPendingInvitations(
                    authentication.getName()
            )
    );
}
@PostMapping("/partnerships/{invitationId}/respond")
public ResponseEntity<String> respondToInvitation(
        @PathVariable Long invitationId,
        @RequestBody PartnershipDecisionRequest request,
        Authentication authentication) {

    accountabilityService.respondToInvitation(
            authentication.getName(),
            invitationId,
            request.isAccept()
    );

    return ResponseEntity.ok(
            request.isAccept()
                    ? "Invitation accepted successfully."
                    : "Invitation rejected successfully."
    );
}
@GetMapping("/partnerships/active")
public ResponseEntity<List<ActivePartnershipResponse>> getActivePartners(
        Authentication authentication) {

    return ResponseEntity.ok(
            accountabilityService.getActivePartners(authentication.getName())
    );
}
@GetMapping("/partnerships/sent")
public ResponseEntity<List<PartnershipResponse>> getSentInvitations(
        Authentication authentication) {

    return ResponseEntity.ok(
            accountabilityService.getSentInvitations(authentication.getName())
    );
}
@PostMapping("/partnerships/{partnershipId}/check-in")
public ResponseEntity<SharedCheckInResponse> checkIn(
        @PathVariable Long partnershipId,
        Authentication authentication) {

    return ResponseEntity.ok(
            sharedCheckInService.checkIn(
                    partnershipId,
                    authentication.getName()
            )
    );
}
@GetMapping("/partnerships/{partnershipId}/check-in")
public ResponseEntity<SharedCheckInResponse> getCheckInStatus(
        @PathVariable Long partnershipId,
        Authentication authentication) {

    return ResponseEntity.ok(
            sharedCheckInService.getCheckInStatus(
                    partnershipId,
                    authentication.getName()
            )
    );
}
@DeleteMapping("/partnerships/{partnershipId}")
public ResponseEntity<Void> endPartnership(
        @PathVariable Long partnershipId,
        Authentication authentication) {

    accountabilityService.endPartnership(
            partnershipId,
            authentication.getName()
    );

    return ResponseEntity.noContent().build();
}
}

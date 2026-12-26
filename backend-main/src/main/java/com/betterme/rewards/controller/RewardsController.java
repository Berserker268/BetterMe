package com.betterme.rewards.controller;

import com.betterme.rewards.dto.ActivePartnershipResponse;
import com.betterme.rewards.dto.BadgeResponse;
import com.betterme.rewards.dto.CheckInReviewRequest;
import com.betterme.rewards.dto.LeaderboardEntryResponse;
import com.betterme.rewards.dto.PartnershipDecisionRequest;
import com.betterme.rewards.dto.PartnershipRequest;
import com.betterme.rewards.dto.PartnershipResponse;
import com.betterme.rewards.dto.PartnershipSummaryResponse;
import com.betterme.rewards.dto.SentInvitationResponse;
import com.betterme.rewards.dto.SharedCheckInHistoryItemResponse;
import com.betterme.rewards.dto.SharedCheckInResponse;
import com.betterme.rewards.dto.UserProgressResponse;
import com.betterme.rewards.dto.XpTransactionResponse;
import com.betterme.rewards.service.AccountabilityService;
import com.betterme.rewards.service.BadgeService;
import com.betterme.rewards.service.FriendsLeaderboardService;
import com.betterme.rewards.service.SharedCheckInService;
import com.betterme.rewards.service.XpService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/rewards")
public class RewardsController {

    private final XpService xpService;
    private final BadgeService badgeService;
    private final AccountabilityService accountabilityService;
    private final SharedCheckInService sharedCheckInService;
    private final FriendsLeaderboardService leaderboardService;

    public RewardsController(
            XpService xpService,
            BadgeService badgeService,
            AccountabilityService accountabilityService,
            SharedCheckInService sharedCheckInService,
            FriendsLeaderboardService leaderboardService) {

        this.xpService = xpService;
        this.badgeService = badgeService;
        this.accountabilityService = accountabilityService;
        this.sharedCheckInService = sharedCheckInService;
        this.leaderboardService = leaderboardService;
    }

    @GetMapping("/me")
    public ResponseEntity<UserProgressResponse> getMyProgress(Authentication authentication) {
        return ResponseEntity.ok(xpService.getUserProgress(authentication.getName()));
    }

    @PostMapping("/check-in")
    public ResponseEntity<String> dailyCheckIn(Authentication authentication) {
        xpService.recordDailyCheckIn(authentication.getName());
        return ResponseEntity.ok("Daily check-in recorded successfully.");
    }

    @GetMapping("/badges")
    public ResponseEntity<List<BadgeResponse>> getMyBadges(Authentication authentication) {
        return ResponseEntity.ok(badgeService.getEarnedBadges(authentication.getName()));
    }

    @GetMapping("/history")
    public ResponseEntity<List<XpTransactionResponse>> getMyXpHistory(Authentication authentication) {
        return ResponseEntity.ok(xpService.getXpHistory(authentication.getName()));
    }

    @GetMapping("/leaderboard")
    public ResponseEntity<List<LeaderboardEntryResponse>> getFriendsLeaderboard(Authentication authentication) {
        return ResponseEntity.ok(leaderboardService.leaderboard(authentication.getName()));
    }

    @PostMapping("/partnerships/invite")
    public ResponseEntity<String> sendPartnershipInvitation(
            @Valid @RequestBody PartnershipRequest request,
            Authentication authentication) {

        accountabilityService.sendInvitation(
                authentication.getName(),
                request.getRecipientEmail()
        );

        return ResponseEntity.ok("Accountability invitation sent successfully.");
    }

    @GetMapping("/partnerships/invitations")
    public ResponseEntity<List<PartnershipResponse>> getPendingInvitations(
            Authentication authentication) {

        return ResponseEntity.ok(
                accountabilityService.getPendingInvitations(authentication.getName())
        );
    }

    @PostMapping("/partnerships/{invitationId}/respond")
    public ResponseEntity<String> respondToInvitation(
            @PathVariable Long invitationId,
            @Valid @RequestBody PartnershipDecisionRequest request,
            Authentication authentication) {

        boolean accept = Boolean.TRUE.equals(request.getAccept());
        accountabilityService.respondToInvitation(
                authentication.getName(),
                invitationId,
                accept
        );

        return ResponseEntity.ok(
                accept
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

    @GetMapping("/partnerships/past")
    public ResponseEntity<List<PartnershipSummaryResponse>> getPastPartnerships(
            Authentication authentication) {

        return ResponseEntity.ok(
                accountabilityService.getPastPartnerships(authentication.getName())
        );
    }

    @GetMapping("/partnerships/sent")
    public ResponseEntity<List<SentInvitationResponse>> getSentInvitations(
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
                sharedCheckInService.checkIn(partnershipId, authentication.getName())
        );
    }

    @GetMapping("/partnerships/{partnershipId}/check-in")
    public ResponseEntity<SharedCheckInResponse> getCheckInStatus(
            @PathVariable Long partnershipId,
            Authentication authentication) {

        return ResponseEntity.ok(
                sharedCheckInService.getCheckInStatus(partnershipId, authentication.getName())
        );
    }

    @GetMapping("/partnerships/{partnershipId}/check-ins")
    public ResponseEntity<List<SharedCheckInHistoryItemResponse>> getCheckInHistory(
            @PathVariable Long partnershipId,
            @RequestParam(defaultValue = "60") int limit,
            Authentication authentication) {

        return ResponseEntity.ok(
                sharedCheckInService.getCheckInHistory(
                        partnershipId,
                        authentication.getName(),
                        limit
                )
        );
    }

    @PostMapping("/partnerships/{partnershipId}/check-ins/{checkInId}/review")
    public ResponseEntity<SharedCheckInHistoryItemResponse> reviewPartnerCheckIn(
            @PathVariable Long partnershipId,
            @PathVariable Long checkInId,
            @Valid @RequestBody CheckInReviewRequest request,
            Authentication authentication) {

        return ResponseEntity.ok(
                sharedCheckInService.reviewPartnerCheckIn(
                        partnershipId,
                        checkInId,
                        authentication.getName(),
                        request.getAction(),
                        request.getNote()
                )
        );
    }

    @DeleteMapping("/partnerships/{partnershipId}")
    public ResponseEntity<Void> endPartnership(
            @PathVariable Long partnershipId,
            Authentication authentication) {

        accountabilityService.endPartnership(partnershipId, authentication.getName());
        return ResponseEntity.noContent().build();
    }
}
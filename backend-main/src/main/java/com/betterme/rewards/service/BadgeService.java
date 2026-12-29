
package com.betterme.rewards.service;

import com.betterme.rewards.model.Badge;
import com.betterme.rewards.model.UserBadge;
import com.betterme.rewards.repository.BadgeRepository;
import com.betterme.rewards.repository.UserBadgeRepository;
import com.betterme.user.User;
import com.betterme.rewards.dto.BadgeResponse;
import com.betterme.user.UserRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.ArrayList;
import java.util.Comparator;

@Service
public class BadgeService {

    private final BadgeRepository badgeRepository;
    private final UserBadgeRepository userBadgeRepository;
    private final UserRepository userRepository;
    private final com.betterme.rewards.repository.UserProgressRepository progress;
    private final com.betterme.challenge.ChallengeMemberRepository challengeMembers;
    private final com.betterme.challenge.ChallengeCheckInRepository checkIns;

    public BadgeService(
            BadgeRepository badgeRepository,
            UserBadgeRepository userBadgeRepository,
            UserRepository userRepository,
            com.betterme.rewards.repository.UserProgressRepository progress,
            com.betterme.challenge.ChallengeMemberRepository challengeMembers,
            com.betterme.challenge.ChallengeCheckInRepository checkIns) {

        this.badgeRepository = badgeRepository;
        this.userBadgeRepository = userBadgeRepository;
        this.userRepository=userRepository;
        this.progress = progress; this.challengeMembers = challengeMembers; this.checkIns = checkIns;
    }

    @Transactional(readOnly = true)
    public List<com.betterme.rewards.dto.BadgeView> catalog(String email) {
        User user = userRepository.findByEmail(email).orElseThrow();
        var totals = progress.findByUserId(user.getId()).orElse(null);
        var earned = userBadgeRepository.findByUserId(user.getId());
        java.util.Map<Long, java.time.LocalDateTime> dates = new java.util.HashMap<>();
        for (var award : earned) dates.put(award.getBadge().getId(), award.getUnlockedAt());
        java.util.Map<Long, Integer> challengeDays = new java.util.HashMap<>();
        for (var member : challengeMembers.findByUserIdAndStatusIn(user.getId(), List.of("INVITED", "ACCEPTED"))) {
            challengeDays.put(member.badgeId(), (int) checkIns.countByMemberIdAndApprovedAtIsNotNull(member.memberId()));
        }
        return badgeRepository.findAll().stream()
                .filter(b -> !b.getRequirementType().equals("CHALLENGE") || challengeDays.containsKey(b.getId()) || dates.containsKey(b.getId()))
                .map(b -> {
                    int value = switch (b.getRequirementType()) {
                        case "TOTAL_XP" -> totals == null ? 0 : totals.getTotalXp();
                        case "LEVEL" -> totals == null ? 1 : totals.getLevel();
                        case "CURRENT_STREAK" -> totals == null || totals.getLastCheckInDate() == null
                                || totals.getLastCheckInDate().isBefore(java.time.LocalDate.now().minusDays(1)) ? 0 : totals.getCurrentStreak();
                        case "CHALLENGE" -> challengeDays.getOrDefault(b.getId(), 0);
                        default -> 0;
                    };
                    boolean unlocked = dates.containsKey(b.getId());
                    if (unlocked) value = Math.max(value, b.getRequirementValue());
                    String unit = b.getRequirementType().equals("TOTAL_XP") ? "XP" : b.getRequirementType().equals("LEVEL") ? "level" : "days";
                    return new com.betterme.rewards.dto.BadgeView(b.getDisplayName(), b.getDescription(), b.getIcon(), unlocked,
                            Math.min(value, b.getRequirementValue()), b.getRequirementValue(), unit, dates.get(b.getId()));
                }).sorted(Comparator.comparing(com.betterme.rewards.dto.BadgeView::earned).reversed()
                        .thenComparing(com.betterme.rewards.dto.BadgeView::name)).toList();
    }

    @Transactional
    public void checkAndUnlockBadges(User user, String requirementType,
                                     int currentValue) {

        List<Badge> badges = badgeRepository.findAll();

        for (Badge badge : badges) {

            if (!badge.getRequirementType().equals(requirementType)) {
                continue;
            }

            if (currentValue < badge.getRequirementValue()) {
                continue;
            }

            boolean alreadyUnlocked =
                    userBadgeRepository.existsByUserIdAndBadgeId(
                            user.getId(), badge.getId()
                    );

            if (alreadyUnlocked) {
                continue;
            }

            UserBadge userBadge = new UserBadge();
            userBadge.setUser(user);
            userBadge.setBadge(badge);

            userBadgeRepository.save(userBadge);
        }
    }
    @Transactional(readOnly = true)
public List<BadgeResponse> getEarnedBadges(String email) {

    User user = userRepository.findByEmail(email)
            .orElseThrow(() ->
                    new IllegalArgumentException("User not found.")
            );

    List<UserBadge> userBadges =
            userBadgeRepository.findByUserId(user.getId());

    List<BadgeResponse> responses = new ArrayList<>();

    for (UserBadge userBadge : userBadges) {

        Badge badge = userBadge.getBadge();

        responses.add(new BadgeResponse(
                badge.getDisplayName(),
                badge.getDescription(),
                badge.getIcon(),
                userBadge.getUnlockedAt()
        ));
    }

    responses.sort(
            Comparator.comparing(
                    BadgeResponse::getUnlockedAt
            ).reversed()
    );

    return responses;
}
}

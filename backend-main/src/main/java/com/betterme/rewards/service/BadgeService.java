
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

    public BadgeService(
            BadgeRepository badgeRepository,
            UserBadgeRepository userBadgeRepository,
            UserRepository userRepository ) {

        this.badgeRepository = badgeRepository;
        this.userBadgeRepository = userBadgeRepository;
        this.userRepository=userRepository;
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
                badge.getName(),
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

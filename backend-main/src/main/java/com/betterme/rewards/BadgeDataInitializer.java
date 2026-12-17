
package com.betterme.rewards;

import com.betterme.rewards.model.Badge;
import com.betterme.rewards.repository.BadgeRepository;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class BadgeDataInitializer {

    @Bean
    CommandLineRunner initializeBadges(BadgeRepository badgeRepository) {
        return args -> {

            createBadge(
                    badgeRepository,
                    "FIRST_STEPS",
                    "First Steps",
                    "Earn your first 100 XP.",
                    "bi-star-fill",
                    "TOTAL_XP",
                    100
            );

            createBadge(
                    badgeRepository,
                    "RISING_STAR",
                    "Rising Star",
                    "Earn 500 XP.",
                    "bi-award-fill",
                    "TOTAL_XP",
                    500
            );

            createBadge(
                    badgeRepository,
                    "LEVEL_UP",
                    "Level Up",
                    "Reach level 2.",
                    "bi-trophy-fill",
                    "LEVEL",
                    2
            );

            createBadge(
                    badgeRepository,
                    "CONSISTENT",
                    "Consistent",
                    "Maintain a 3-day streak.",
                    "bi-fire",
                    "CURRENT_STREAK",
                    3
            );

            createBadge(
                    badgeRepository,
                    "DEDICATED",
                    "Dedicated",
                    "Maintain a 7-day streak.",
                    "bi-lightning-fill",
                    "CURRENT_STREAK",
                    7
            );

            createBadge(
                    badgeRepository,
                    "UNSTOPPABLE",
                    "Unstoppable",
                    "Maintain a 30-day streak.",
                    "bi-gem",
                    "CURRENT_STREAK",
                    30
            );
        };
    }

    private void createBadge(
            BadgeRepository repository,
            String code,
            String name,
            String description,
            String icon,
            String requirementType,
            int requirementValue) {

        if (repository.existsByCode(code)) {
            return;
        }

        Badge badge = new Badge();

        badge.setCode(code);
        badge.setName(name);
        badge.setDescription(description);
        badge.setIcon(icon);
        badge.setRequirementType(requirementType);
        badge.setRequirementValue(requirementValue);

        repository.save(badge);
    }
}

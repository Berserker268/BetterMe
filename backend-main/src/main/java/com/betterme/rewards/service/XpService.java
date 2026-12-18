package com.betterme.rewards.service;
import java.time.LocalDate;
import com.betterme.rewards.dto.UserProgressResponse;
import com.betterme.rewards.dto.XpTransactionResponse;
import com.betterme.rewards.model.UserProgress;
import com.betterme.rewards.model.XpTransaction;
import com.betterme.rewards.repository.UserProgressRepository;
import com.betterme.rewards.repository.XpTransactionRepository;
import com.betterme.user.User;
import com.betterme.user.UserRepository;
import com.betterme.rewards.service.BadgeService;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class XpService {

    @Transactional(readOnly = true)
    public UserProgressResponse shellProgress() {
        String email = org.springframework.security.core.context.SecurityContextHolder
                .getContext().getAuthentication().getName();
        return getUserProgress(email);
    }

    private final UserProgressRepository userProgressRepository;
    private final XpTransactionRepository xpTransactionRepository;
    private final UserRepository userRepository;
    private final BadgeService badgeService;
    public XpService(
            UserProgressRepository userProgressRepository,
            XpTransactionRepository xpTransactionRepository,
            UserRepository userRepository ,
            BadgeService badgeService) {

        this.userProgressRepository = userProgressRepository;
        this.xpTransactionRepository = xpTransactionRepository;
        this.userRepository = userRepository;
        this.badgeService = badgeService;
    }

    @Transactional
    public void awardXp(
            String email,
            String activityType,
            String referenceKey,
            int xpAmount) {

        if (xpAmount <= 0) {
            throw new IllegalArgumentException(
                    "XP amount must be greater than zero."
            );
        }

        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new IllegalArgumentException("User not found.")
                );

        // Prevent duplicate XP awards.
        if (xpTransactionRepository.existsByUserIdAndReferenceKey(
                user.getId(), referenceKey)) {
            return;
        }

        // Find or create the user's progress record.
        UserProgress progress = userProgressRepository
                .findByUserId(user.getId())
                .orElseGet(() -> {
                    UserProgress newProgress = new UserProgress();
                    newProgress.setUser(user);
                    return newProgress;
                });

        // Record the XP transaction.
        XpTransaction transaction = new XpTransaction();
        transaction.setUser(user);
        transaction.setActivityType(activityType);
        transaction.setReferenceKey(referenceKey);
        transaction.setXpAmount(xpAmount);

        xpTransactionRepository.save(transaction);

        // Update total XP.
        int totalXp = progress.getTotalXp() + xpAmount;
        progress.setTotalXp(totalXp);

        // Calculate level.
        int level = 1 + (int) Math.sqrt(totalXp / 100.0);
        progress.setLevel(level);

        userProgressRepository.save(progress);
        badgeService.checkAndUnlockBadges(user, "TOTAL_XP", totalXp);
        badgeService.checkAndUnlockBadges(user, "LEVEL", level);
    }
    @Transactional
public void recordDailyCheckIn(String email) {

    User user = userRepository.findByEmail(email)
            .orElseThrow(() ->
                    new IllegalArgumentException("User not found.")
            );

    UserProgress progress = userProgressRepository
            .findByUserId(user.getId())
            .orElseGet(() -> {
                UserProgress newProgress = new UserProgress();
                newProgress.setUser(user);
                return newProgress;
            });

    LocalDate today = LocalDate.now();
    LocalDate lastDate = progress.getLastCheckInDate();

    // Prevent multiple check-ins on the same day.
    if (today.equals(lastDate)) {
        return;
    }

    // Update daily streak.
    int nextStreak = today.minusDays(1).equals(lastDate)
            ? progress.getCurrentStreak() + 1
            : 1;

    progress.setCurrentStreak(nextStreak);

    if (nextStreak > progress.getLongestStreak()) {
        progress.setLongestStreak(nextStreak);
    }

    progress.setLastCheckInDate(today);

    userProgressRepository.save(progress);
    awardXp(
        email,
        "DAILY_CHECK_IN",
        "CHECK_IN_" + today,
        5
);

    // Check streak-based badges.
    badgeService.checkAndUnlockBadges(
            user, "CURRENT_STREAK", nextStreak
    );
}
   @Transactional(readOnly = true)
public List<XpTransactionResponse> getXpHistory(String email) {

    User user = userRepository.findByEmail(email)
            .orElseThrow(() ->
                    new IllegalArgumentException("User not found.")
            );

    List<XpTransaction> transactions =
            xpTransactionRepository
                    .findByUserIdOrderByCreatedAtDesc(user.getId());

    return transactions.stream()
            .map(transaction -> new XpTransactionResponse(
                    transaction.getActivityType(),
                    transaction.getXpAmount(),
                    transaction.getCreatedAt()
            ))
            .collect(Collectors.toList());
}
    @Transactional(readOnly = true)
public UserProgressResponse getUserProgress(String email) {

    User user = userRepository.findByEmail(email)
            .orElseThrow(() ->
                    new IllegalArgumentException("User not found.")
            );

    UserProgress progress = userProgressRepository
            .findByUserId(user.getId())
            .orElseGet(() -> {
                UserProgress newProgress = new UserProgress();
                newProgress.setUser(user);
                return newProgress;
            });

   LocalDate lastCheckIn = progress.getLastCheckInDate();
   int activeStreak = lastCheckIn != null && !lastCheckIn.isBefore(LocalDate.now().minusDays(1))
           ? progress.getCurrentStreak() : 0;
   return new UserProgressResponse(
        progress.getTotalXp(),
        progress.getLevel(),
        activeStreak,
        progress.getLongestStreak(),
        progress.getLastCheckInDate()
);
}
}

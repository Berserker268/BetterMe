package com.betterme.challenge;

import jakarta.validation.constraints.*;
import java.time.*;
import java.util.*;

public final class ChallengeViews {
    private ChallengeViews() {}
    public record Create(@NotBlank @Size(max = 100) String title,
                         @NotBlank @Size(max = 1000) String description,
                         @NotNull LocalDate startDate, int durationDays,
                         @NotBlank String badgeStyle,
                         @NotBlank @Size(max = 60) String badgeName,
                         @NotNull @Size(max = 29) List<@NotNull Long> friendIds) {}
    public record Invite(@NotNull @Size(min = 1, max = 29) List<@NotNull Long> friendIds) {}
    public record Respond(@NotNull Boolean accept) {}
    public record Summary(Long id, String title, String description, LocalDate startDate, LocalDate endDate,
                          int durationDays, String phase, String membership, boolean creator,
                          String badgeIcon, String badgeName, int points, int completedDays, int participants, boolean checkedInToday, boolean approvedToday) {}
    public record Member(Long id, String name, String photoUrl, String status, int rank, int points,
                         int completedDays, int streak, int consistency, boolean currentUser, boolean checkedInToday) {}
    public record CheckIn(Long id, Long userId, String name, LocalDate date, String note, String photoUrl,
                          boolean approved, String approvedBy, boolean canReview) {}
    public record Detail(Summary challenge, List<Member> members, List<CheckIn> checkIns,
                         LocalDate today, String timezone, boolean canCheckIn, boolean canInvite) {}
    public record Changed(Set<Long> recipients, Long challengeId) {}
}

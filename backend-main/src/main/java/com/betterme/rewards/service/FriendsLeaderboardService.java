package com.betterme.rewards.service;

import com.betterme.profile.service.ProfileService;
import com.betterme.rewards.dto.LeaderboardEntryResponse;
import com.betterme.rewards.model.UserProgress;
import com.betterme.rewards.repository.UserProgressRepository;
import com.betterme.social.model.Friendship;
import com.betterme.social.repository.FriendshipRepository;
import com.betterme.user.User;
import com.betterme.user.UserRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class FriendsLeaderboardService {

    private final UserRepository userRepository;
    private final FriendshipRepository friendshipRepository;
    private final UserProgressRepository userProgressRepository;
    private final ProfileService profileService;

    public FriendsLeaderboardService(
            UserRepository userRepository,
            FriendshipRepository friendshipRepository,
            UserProgressRepository userProgressRepository,
            ProfileService profileService) {

        this.userRepository = userRepository;
        this.friendshipRepository = friendshipRepository;
        this.userProgressRepository = userProgressRepository;
        this.profileService = profileService;
    }

    @Transactional(readOnly = true)
    public List<LeaderboardEntryResponse> leaderboard(String email) {
        User viewer = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));

        Map<Long, User> participants = new LinkedHashMap<>();
        participants.put(viewer.getId(), viewer);

        for (Friendship f : friendshipRepository.friends(viewer.getId(), Pageable.unpaged())) {
            User friend = f.getLowUser().getId().equals(viewer.getId()) ? f.getHighUser() : f.getLowUser();
            participants.putIfAbsent(friend.getId(), friend);
        }

        LocalDate cutoff = LocalDate.now().minusDays(1);
        List<Row> rows = new ArrayList<>(participants.size());

        for (User person : participants.values()) {
            UserProgress progress = userProgressRepository.findByUserId(person.getId()).orElse(null);
            int totalXp = progress == null || progress.getTotalXp() == null ? 0 : progress.getTotalXp();
            int level = progress == null || progress.getLevel() == null ? 1 : progress.getLevel();
            int longest = progress == null || progress.getLongestStreak() == null ? 0 : progress.getLongestStreak();
            LocalDate lastCheckIn = progress == null ? null : progress.getLastCheckInDate();
            int activeStreak = progress != null && lastCheckIn != null && !lastCheckIn.isBefore(cutoff)
                    ? (progress.getCurrentStreak() == null ? 0 : progress.getCurrentStreak())
                    : 0;

            rows.add(new Row(
                    person.getId(),
                    person.getFullName(),
                    initials(person.getFullName()),
                    profileService.photoUrlFor(person.getId()),
                    totalXp,
                    level,
                    activeStreak,
                    longest,
                    person.getId().equals(viewer.getId())
            ));
        }

        rows.sort(Comparator
                .comparingInt(Row::totalXp).reversed()
                .thenComparing(Comparator.comparingInt(Row::currentStreak).reversed())
                .thenComparing(r -> r.name().toLowerCase(Locale.ROOT)));

        List<LeaderboardEntryResponse> result = new ArrayList<>(rows.size());
        for (int i = 0; i < rows.size(); i++) {
            Row r = rows.get(i);
            result.add(new LeaderboardEntryResponse(
                    i + 1,
                    r.userId(),
                    r.name(),
                    r.initials(),
                    r.photoUrl(),
                    r.totalXp(),
                    r.level(),
                    r.currentStreak(),
                    r.longestStreak(),
                    r.currentUser()
            ));
        }
        return result;
    }

    private String initials(String name) {
        if (name == null || name.isBlank()) return "?";
        StringBuilder out = new StringBuilder();
        Arrays.stream(name.strip().split("\\s+"))
                .filter(s -> !s.isEmpty())
                .limit(2)
                .forEach(s -> out.appendCodePoint(s.codePointAt(0)));
        return out.toString().toUpperCase(Locale.ROOT);
    }

    private record Row(
            Long userId,
            String name,
            String initials,
            String photoUrl,
            int totalXp,
            int level,
            int currentStreak,
            int longestStreak,
            boolean currentUser
    ) {}
}

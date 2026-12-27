package com.betterme.home;

import com.betterme.goal.model.GoalStatus;
import com.betterme.goal.repository.GoalRepository;
import com.betterme.journal.repository.JournalEntryRepository;
import com.betterme.fitness.repository.WorkoutRepository;
import com.betterme.prayer.repository.PrayerLogRepository;
import com.betterme.rewards.repository.UserBadgeRepository;
import com.betterme.rewards.repository.XpTransactionRepository;
import com.betterme.rewards.service.XpService;
import com.betterme.social.repository.SocialPostRepository;
import com.betterme.profile.service.ProfileService;
import com.betterme.user.UserRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
@Transactional(readOnly = true)
public class HomeService {
    public record Task(String title, String label, String link, boolean done) {}
    public record Friend(String name, String initials, String photoUrl, String text, String time) {}
    public record Activity(String text, String icon, String link, Instant at, String time) {}
    public record Dashboard(String firstName, int goalProgress, long goalCount, int xp, int level,
            int streak, int bestStreak, long badges, long levelEarned, long levelRequired,
            int levelPercent, long nextLevelRemaining, List<Task> tasks, List<Friend> friends, List<Activity> activities) {}
    private final UserRepository users;
    private final GoalRepository goals;
    private final JournalEntryRepository journals;
    private final WorkoutRepository workouts;
    private final PrayerLogRepository prayers;
    private final UserBadgeRepository badges;
    private final XpTransactionRepository transactions;
    private final XpService xp;
    private final SocialPostRepository posts;
    private final ProfileService profiles;

    public HomeService(UserRepository users, GoalRepository goals, JournalEntryRepository journals,
            WorkoutRepository workouts, PrayerLogRepository prayers, UserBadgeRepository badges,
            XpTransactionRepository transactions, XpService xp, SocialPostRepository posts, ProfileService profiles) {
        this.users = users; this.goals = goals; this.journals = journals; this.workouts = workouts;
        this.prayers = prayers; this.badges = badges; this.transactions = transactions;
        this.xp = xp; this.posts = posts; this.profiles = profiles;
    }

    public Dashboard dashboard(String email) {
        var user = users.findByEmail(email).orElseThrow();
        Long id = user.getId();
        LocalDate today = LocalDate.now(); // Same day boundary as Rewards and Journal.
        var progress = xp.getUserProgress(email);
        int level = progress.getLevel();
        long base = 100L * (level - 1) * (level - 1), ceiling = 100L * level * level;
        long earned = Math.max(0, progress.getTotalXp() - base), required = ceiling - base;
        Double average = goals.averageProgress(id);
        List<Task> tasks = new ArrayList<>();
        tasks.add(new Task("Daily check-in", "+5 XP on Progress", "/rewards", today.equals(progress.getLastCheckInDate())));
        tasks.add(new Task("Write today's reflection", "Journal", "/journal", journals.existsByUserIdAndEntryDate(id, today)));
        tasks.add(new Task("Log a workout", "Fitness", "/fitness", workouts.existsByUserIdAndPerformedOn(id, today)));
        goals.findFirstByUserIdAndStatusNotAndDeadlineIsNotNullOrderByDeadlineAscIdAsc(id, GoalStatus.COMPLETED)
            .ifPresent(goal -> tasks.add(new Task(goal.getTitle(), goal.getDeadline().equals(today) ? "Due today"
                : (goal.getDeadline().isBefore(today) ? "Overdue: " : "Next deadline: ") + goal.getDeadline().format(DateTimeFormatter.ofPattern("MMM d")), "/goals", false)));
        List<Friend> friends = posts.friendsActivity(id, PageRequest.of(0, 2, Sort.by("createdAt").descending().and(Sort.by("id").descending())))
            .stream().map(post -> new Friend(post.getAuthor().getFullName(), initials(post.getAuthor().getFullName()),
                profiles.photoUrlFor(post.getAuthor().getId()), excerpt(post.getText(), 95), ago(post.getCreatedAt()))).toList();
        List<Activity> activity = new ArrayList<>();
        for (var transaction : transactions.findTop3ByUserIdOrderByCreatedAtDescIdDesc(id)) {
            String label = switch (transaction.getActivityType()) {
                case "GOAL_COMPLETED" -> "Completed a goal";
                case "JOURNAL_ENTRY" -> "Saved a reflection";
                case "DAILY_CHECK_IN" -> "Daily check-in";
                default -> "Earned experience";
            };
            String link = switch (transaction.getActivityType()) {
                case "GOAL_COMPLETED" -> "/goals"; case "JOURNAL_ENTRY" -> "/journal"; default -> "/rewards";
            };
            Instant at = transaction.getCreatedAt().atZone(ZoneId.systemDefault()).toInstant();
            activity.add(new Activity(label + " / +" + transaction.getXpAmount() + " XP", "trophy", link, at, ago(at)));
        }
        for (var workout : workouts.findTop3ByUserIdOrderByCreatedAtDescIdDesc(id)) {
            activity.add(new Activity("Logged " + excerpt(workout.getTitle(), 55), "activity", "/fitness", workout.getCreatedAt(), ago(workout.getCreatedAt())));
        }
        for (var prayer : prayers.findTop3ByUserIdOrderByPrayedAtDescIdDesc(id)) {
            activity.add(new Activity("Marked " + prayer.getPrayerName() + " as prayed", "moon-stars", "/prayer", prayer.getPrayedAt(), ago(prayer.getPrayedAt())));
        }
        activity.sort(Comparator.comparing(Activity::at).reversed());
        return new Dashboard(user.getFullName().strip().split("\\s+")[0], average == null ? 0 : (int) Math.round(average),
            goals.countByUserId(id), progress.getTotalXp(), level, progress.getCurrentStreak(), progress.getLongestStreak(),
            badges.countByUserId(id), earned, required, (int) Math.min(100, Math.round(earned * 100.0 / required)),
            Math.max(0, ceiling - progress.getTotalXp()), tasks, friends, activity.stream().limit(3).toList());
    }
    private String excerpt(String text, int limit) {
        String clean = text.replaceAll("\\s+", " ").strip();
        return clean.length() > limit ? clean.substring(0, limit - 1) + "…" : clean;
    }
    private String initials(String name) {
        StringBuilder out = new StringBuilder();
        Arrays.stream(name.strip().split("\\s+")).filter(s -> !s.isEmpty()).limit(2).forEach(s -> out.appendCodePoint(s.codePointAt(0)));
        return out.toString().toUpperCase(Locale.ROOT);
    }
    private String ago(Instant time) {
        long seconds = Math.max(0, Duration.between(time, Instant.now()).getSeconds());
        if (seconds < 60) return "Just now";
        if (seconds < 3600) return seconds / 60 + "m ago";
        if (seconds < 86400) return seconds / 3600 + "h ago";
        if (seconds < 604800) return seconds / 86400 + "d ago";
        return time.atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("MMM d"));
    }
}

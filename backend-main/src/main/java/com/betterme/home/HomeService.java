package com.betterme.home;

import com.betterme.fitness.model.Workout;
import com.betterme.fitness.repository.WorkoutRepository;
import com.betterme.goal.model.Goal;
import com.betterme.goal.model.GoalStatus;
import com.betterme.goal.repository.GoalRepository;
import com.betterme.journal.repository.JournalEntryRepository;
import com.betterme.notification.repository.NotificationRepository;
import com.betterme.pet.dto.PetResponse;
import com.betterme.pet.service.VirtualPetService;
import com.betterme.prayer.repository.PrayerLogRepository;
import com.betterme.profile.service.ProfileService;
import com.betterme.rewards.dto.ActivePartnershipResponse;
import com.betterme.rewards.dto.BadgeResponse;
import com.betterme.rewards.dto.SharedCheckInResponse;
import com.betterme.rewards.repository.XpTransactionRepository;
import com.betterme.rewards.service.AccountabilityService;
import com.betterme.rewards.service.BadgeService;
import com.betterme.rewards.service.SharedCheckInService;
import com.betterme.rewards.service.XpService;
import com.betterme.social.repository.SocialPostRepository;
import com.betterme.user.UserRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

@Service
@Transactional(readOnly = true)
public class HomeService {

    public record Task(String title, String label, String link, boolean done) {}
    public record Friend(String name, String initials, String photoUrl, String text, String time) {}
    public record Activity(String text, String icon, String link, Instant at, String time) {}
    public record GoalPriority(Long id, String title, int progress, String status, String dueLabel, boolean overdue) {}
    public record BadgeSummary(String name, String icon) {}
    public record JournalSummary(boolean writtenToday, long totalEntries) {}
    public record FitnessSummary(boolean workedOutToday, int workoutsLast7Days, int minutesLast7Days) {}
    public record BetterThanYesterday(int todayScore, int yesterdayScore, int delta, String summary) {}
    public record PetSummary(
            String name,
            String stage,
            String stageTitle,
            int health,
            String mood,
            String moodLabel,
            int progressPercent,
            boolean maxStage,
            String nextStageTitle,
            boolean interactedToday
    ) {}
    public record PartnerSummary(
            boolean hasActivePartner,
            Long partnershipId,
            String partnerName,
            int sharedStreak,
            int longestSharedStreak,
            boolean viewerCheckedInToday,
            boolean partnerCheckedInToday,
            boolean bothCheckedInToday,
            int pendingReceivedInvites,
            int pendingSentInvites
    ) {}

    public record Dashboard(
            String firstName,
            int goalProgress,
            long goalCount,
            int xp,
            int level,
            int streak,
            int bestStreak,
            long badges,
            long levelEarned,
            long levelRequired,
            int levelPercent,
            long nextLevelRemaining,
            List<Task> tasks,
            List<Friend> friends,
            List<Activity> activities,
            boolean checkedInToday,
            long completedGoalCount,
            List<GoalPriority> priorityGoals,
            JournalSummary journal,
            FitnessSummary fitness,
            long prayersLoggedToday,
            long unreadNotifications,
            List<BadgeSummary> recentBadges,
            PetSummary pet,
            PartnerSummary partner,
            BetterThanYesterday betterThanYesterday
    ) {}

    private static final DateTimeFormatter SHORT_DATE = DateTimeFormatter.ofPattern("MMM d");

    private final UserRepository users;
    private final GoalRepository goals;
    private final JournalEntryRepository journals;
    private final WorkoutRepository workouts;
    private final PrayerLogRepository prayers;
    private final XpTransactionRepository transactions;
    private final XpService xp;
    private final BadgeService badgeService;
    private final SocialPostRepository posts;
    private final ProfileService profiles;
    private final NotificationRepository notifications;
    private final AccountabilityService accountability;
    private final SharedCheckInService sharedCheckIns;
    private final VirtualPetService virtualPets;

    public HomeService(
            UserRepository users,
            GoalRepository goals,
            JournalEntryRepository journals,
            WorkoutRepository workouts,
            PrayerLogRepository prayers,
            XpTransactionRepository transactions,
            XpService xp,
            BadgeService badgeService,
            SocialPostRepository posts,
            ProfileService profiles,
            NotificationRepository notifications,
            AccountabilityService accountability,
            SharedCheckInService sharedCheckIns,
            VirtualPetService virtualPets) {

        this.users = users;
        this.goals = goals;
        this.journals = journals;
        this.workouts = workouts;
        this.prayers = prayers;
        this.transactions = transactions;
        this.xp = xp;
        this.badgeService = badgeService;
        this.posts = posts;
        this.profiles = profiles;
        this.notifications = notifications;
        this.accountability = accountability;
        this.sharedCheckIns = sharedCheckIns;
        this.virtualPets = virtualPets;
    }

    public Dashboard dashboard(String email) {
        var user = users.findByEmail(email).orElseThrow();
        Long id = user.getId();
        LocalDate today = LocalDate.now(); // Same day boundary as Rewards, Journal, and Virtual Pet.

        var progress = xp.getUserProgress(email);
        int level = progress.getLevel();
        long base = 100L * (level - 1) * (level - 1);
        long ceiling = 100L * level * level;
        long earned = Math.max(0, progress.getTotalXp() - base);
        long required = ceiling - base;
        boolean checkedInToday = today.equals(progress.getLastCheckInDate());

        // Goals: compute overview, completed count, and top 3 priorities in one query.
        List<Goal> allGoals = goals.findByUserId(id);
        long goalCount = allGoals.size();
        long completedGoalCount = allGoals.stream()
                .filter(g -> g.getStatus() == GoalStatus.COMPLETED)
                .count();
        int goalProgress = goalCount == 0
                ? 0
                : (int) Math.round(allGoals.stream().mapToInt(g -> g.getProgress() == null ? 0 : g.getProgress()).average().orElse(0));

        List<GoalPriority> priorityGoals = allGoals.stream()
                .filter(g -> g.getStatus() != GoalStatus.COMPLETED)
                .sorted(Comparator
                        .comparing(Goal::getDeadline, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(Goal::getId))
                .limit(3)
                .map(goal -> {
                    LocalDate deadline = goal.getDeadline();
                    boolean overdue = deadline != null && deadline.isBefore(today);
                    String dueLabel = deadline == null
                            ? "No deadline"
                            : deadline.equals(today)
                                    ? "Due today"
                                    : (overdue ? "Overdue · " : "Due ") + deadline.format(SHORT_DATE);
                    return new GoalPriority(
                            goal.getId(),
                            excerpt(goal.getTitle(), 64),
                            goal.getProgress() == null ? 0 : goal.getProgress(),
                            goal.getStatus().name(),
                            dueLabel,
                            overdue
                    );
                })
                .toList();

        // Journal privacy: never read entry content, mood, or titles — only completion flag & count.
        boolean journaledToday = journals.existsByUserIdAndEntryDate(id, today);
        long totalJournalEntries = journals.countByUserId(id);
        JournalSummary journalSummary = new JournalSummary(journaledToday, totalJournalEntries);

        // Fitness: 7-day window (including today) in one query.
        List<Workout> weekWorkouts = workouts.inRange(id, today.minusDays(6), today);
        boolean workedOutToday = weekWorkouts.stream().anyMatch(w -> today.equals(w.getPerformedOn()));
        int minutesLast7Days = (int) Math.round(
                weekWorkouts.stream().mapToInt(Workout::getDurationSeconds).sum() / 60.0
        );
        FitnessSummary fitnessSummary = new FitnessSummary(workedOutToday, weekWorkouts.size(), minutesLast7Days);

        // Prayer count today (next prayer time is loaded asynchronously by home-prayer.js).
        long prayersLoggedToday = prayers.countByUserIdAndPrayerDate(id, today);

        // Better Than Yesterday score (4 daily pillars x 25 pts = 100 max, comparing today vs yesterday).
        LocalDate yesterday = today.minusDays(1);
        boolean checkedInYesterday = yesterday.equals(progress.getLastCheckInDate())
                || transactions.existsByUserIdAndReferenceKey(id, "CHECK_IN_" + yesterday);
        boolean journaledYesterday = journals.existsByUserIdAndEntryDate(id, yesterday);
        boolean workedOutYesterday = weekWorkouts.stream().anyMatch(w -> yesterday.equals(w.getPerformedOn()));
        boolean prayedYesterday = prayers.countByUserIdAndPrayerDate(id, yesterday) > 0;

        int todayScore = (checkedInToday ? 25 : 0)
                + (journaledToday ? 25 : 0)
                + (workedOutToday ? 25 : 0)
                + (prayersLoggedToday > 0 ? 25 : 0);
        int yesterdayScore = (checkedInYesterday ? 25 : 0)
                + (journaledYesterday ? 25 : 0)
                + (workedOutYesterday ? 25 : 0)
                + (prayedYesterday ? 25 : 0);
        int btyDelta = todayScore - yesterdayScore;
        String btySummary = (todayScore == 0 && yesterdayScore == 0)
                ? "Take one small step today to beat yesterday."
                : btyDelta > 0
                        ? "+" + btyDelta + " pts ahead of yesterday!"
                        : btyDelta == 0
                                ? "Matching yesterday's pace — one more step puts you ahead."
                                : Math.abs(btyDelta) + " pts to match yesterday's pace.";
        BetterThanYesterday betterThanYesterday = new BetterThanYesterday(todayScore, yesterdayScore, btyDelta, btySummary);

        // Notifications unread count.
        long unreadNotifications = notifications.countByUserIdAndReadFalse(id);

        // Badges (reuse BadgeService).
        List<BadgeResponse> earnedBadges = badgeService.getEarnedBadges(email);
        List<BadgeSummary> recentBadges = earnedBadges.stream()
                .limit(3)
                .map(b -> new BadgeSummary(b.getName(), b.getIcon()))
                .toList();

        // Virtual Pet (read-only snapshot so HomeService remains readOnly = true).
        PetResponse petResponse = virtualPets.getPetSnapshot(email);
        PetSummary petSummary = new PetSummary(
                petResponse.name(),
                petResponse.stage(),
                petResponse.stageTitle(),
                petResponse.health(),
                petResponse.mood(),
                petResponse.moodLabel(),
                petResponse.stageProgressPercent(),
                petResponse.maxStage(),
                petResponse.nextStageTitle(),
                petResponse.interactedToday()
        );

        // Accountability Partner summary (reuse AccountabilityService & SharedCheckInService).
        List<ActivePartnershipResponse> activePartners = accountability.getActivePartners(email);
        int pendingReceived = accountability.getPendingInvitations(email).size();
        int pendingSent = accountability.getSentInvitations(email).size();
        PartnerSummary partnerSummary;
        if (activePartners.isEmpty()) {
            partnerSummary = new PartnerSummary(
                    false, null, null, 0, 0, false, false, false, pendingReceived, pendingSent
            );
        } else {
            ActivePartnershipResponse lead = activePartners.getFirst();
            SharedCheckInResponse checkIn = sharedCheckIns.getCheckInStatus(lead.getPartnershipId(), email);
            partnerSummary = new PartnerSummary(
                    true,
                    lead.getPartnershipId(),
                    lead.getPartnerName(),
                    checkIn.getCurrentStreak() == null ? 0 : checkIn.getCurrentStreak(),
                    checkIn.getLongestStreak() == null ? 0 : checkIn.getLongestStreak(),
                    checkIn.isViewerCheckedIn(),
                    checkIn.isPartnerCheckedIn(),
                    checkIn.isBothCheckedIn(),
                    pendingReceived,
                    pendingSent
            );
        }

        // Daily checklist.
        List<Task> tasks = new ArrayList<>();
        tasks.add(new Task("Daily check-in", "+5 XP on Progress", "/rewards", checkedInToday));
        tasks.add(new Task("Write today's reflection", "Private journal", "/journal", journaledToday));
        tasks.add(new Task("Log a workout", "Fitness", "/fitness", workedOutToday));
        if (partnerSummary.hasActivePartner()) {
            tasks.add(new Task(
                    "Shared check-in with " + partnerSummary.partnerName(),
                    partnerSummary.bothCheckedInToday()
                            ? "Both checked in"
                            : partnerSummary.viewerCheckedInToday() ? "Waiting on partner" : "Accountability partner",
                    "/rewards#accountability-hub",
                    partnerSummary.viewerCheckedInToday()
            ));
        } else if (!priorityGoals.isEmpty()) {
            GoalPriority topGoal = priorityGoals.getFirst();
            tasks.add(new Task(topGoal.title(), topGoal.dueLabel(), "/goals", false));
        }

        List<Friend> friends = posts.friendsActivity(
                        id, PageRequest.of(0, 2, Sort.by("createdAt").descending().and(Sort.by("id").descending())))
                .stream()
                .map(post -> new Friend(
                        post.getAuthor().getFullName(),
                        initials(post.getAuthor().getFullName()),
                        profiles.photoUrlFor(post.getAuthor().getId()),
                        excerpt(post.getText(), 95),
                        ago(post.getCreatedAt())))
                .toList();

        List<Activity> activity = new ArrayList<>();
        for (var transaction : transactions.findTop3ByUserIdOrderByCreatedAtDescIdDesc(id)) {
            String label = switch (transaction.getActivityType()) {
                case "GOAL_COMPLETED" -> "Completed a goal";
                case "JOURNAL_ENTRY" -> "Saved a reflection";
                case "DAILY_CHECK_IN" -> "Daily check-in";
                default -> "Earned experience";
            };
            String link = switch (transaction.getActivityType()) {
                case "GOAL_COMPLETED" -> "/goals";
                case "JOURNAL_ENTRY" -> "/journal";
                default -> "/rewards";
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

        String firstName = user.getFullName() == null || user.getFullName().isBlank()
                ? "friend"
                : user.getFullName().strip().split("\\s+")[0];

        return new Dashboard(
                firstName,
                goalProgress,
                goalCount,
                progress.getTotalXp(),
                level,
                progress.getCurrentStreak(),
                progress.getLongestStreak(),
                earnedBadges.size(),
                earned,
                required,
                (int) Math.min(100, Math.round(earned * 100.0 / required)),
                Math.max(0, ceiling - progress.getTotalXp()),
                tasks,
                friends,
                activity.stream().limit(4).toList(),
                checkedInToday,
                completedGoalCount,
                priorityGoals,
                journalSummary,
                fitnessSummary,
                prayersLoggedToday,
                unreadNotifications,
                recentBadges,
                petSummary,
                partnerSummary,
                betterThanYesterday
        );
    }

    private String excerpt(String text, int limit) {
        if (text == null) return "";
        String clean = text.replaceAll("\\s+", " ").strip();
        return clean.length() > limit ? clean.substring(0, limit - 1) + "…" : clean;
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

    private String ago(Instant time) {
        long seconds = Math.max(0, Duration.between(time, Instant.now()).getSeconds());
        if (seconds < 60) return "Just now";
        if (seconds < 3600) return seconds / 60 + "m ago";
        if (seconds < 86400) return seconds / 3600 + "h ago";
        if (seconds < 604800) return seconds / 86400 + "d ago";
        return time.atZone(ZoneId.systemDefault()).format(SHORT_DATE);
    }
}

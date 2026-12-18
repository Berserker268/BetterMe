package com.betterme.analytics.service;

import com.betterme.analytics.model.ReportPreference;
import com.betterme.analytics.repository.ReportPreferenceRepository;
import com.betterme.goal.model.Goal;
import com.betterme.goal.repository.GoalRepository;
import com.betterme.user.User;
import com.betterme.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.TextStyle;
import java.time.temporal.ChronoUnit;
import java.util.*;
import static com.betterme.analytics.dto.AnalyticsViews.*;

/**
 * Builds the analytics overview and runs the weekly email. Everything is for the signed-in user (found by email).
 * Not transactional on purpose: sources that read plain tables must not share a transaction (a failed query would poison it).
 */
@Service
public class AnalyticsService {
    private static final Logger log = LoggerFactory.getLogger(AnalyticsService.class);
    private static final Duration MANUAL_COOLDOWN = Duration.ofMinutes(5);
    private static final int MAX_GOALS_SHOWN = 100;

    private final UserRepository users;
    private final GoalRepository goals;
    private final GoalSnapshotService snapshots;
    private final ReportPrefsService prefsService;
    private final ReportPreferenceRepository prefs;
    private final WeeklyReportMailer mailer;
    private final Map<String, MetricSource> sources = new HashMap<>();
    private final String defaultZone;
    private final String baseUrl;
    private final DayOfWeek reportDay;
    private final int reportHour;

    public AnalyticsService(UserRepository users, GoalRepository goals, GoalSnapshotService snapshots,
                            ReportPrefsService prefsService, ReportPreferenceRepository prefs, WeeklyReportMailer mailer,
                            List<MetricSource> allSources,
                            @Value("${betterme.analytics.default-zone:Asia/Dhaka}") String defaultZone,
                            @Value("${app.base-url:http://localhost:8080}") String baseUrl,
                            @Value("${betterme.analytics.report.day:MONDAY}") String reportDay,
                            @Value("${betterme.analytics.report.hour:8}") int reportHour) {
        this.users = users;
        this.goals = goals;
        this.snapshots = snapshots;
        this.prefsService = prefsService;
        this.prefs = prefs;
        this.mailer = mailer;
        for (MetricSource s : allSources) {
            MetricSource current = sources.get(s.key());
            // a hand-written source replaces the config-driven fallback for the same key
            if (current == null || (current.fallback() && !s.fallback())) sources.put(s.key(), s);
        }
        this.defaultZone = defaultZone;
        this.baseUrl = baseUrl;
        this.reportDay = parseDay(reportDay);
        this.reportHour = Math.max(0, Math.min(23, reportHour));
    }

    // ================================================= overview
    public Overview overview(String email, String tz, Integer range) {
        User viewer = user(email);
        ZoneId zone = zone(tz);
        LocalDate today = LocalDate.now(zone);
        int rangeDays = range == null ? 30 : range;
        if (rangeDays != 14 && rangeDays != 30 && rangeDays != 90) throw bad("Choose 14, 30 or 90 days.");
        snapshots.record(viewer.getId(), today); // goals keep no history, so today's level is saved on every visit
        LocalDate weekStart = WeeklyComparator.weekStart(today);
        return compute(viewer, today, weekStart, (int) ChronoUnit.DAYS.between(weekStart, today) + 1, rangeDays);
    }

    Overview compute(User user, LocalDate asOf, LocalDate weekStart, int daysElapsed, int rangeDays) {
        LocalDate from = weekStart.minusDays(7);
        LocalDate trendFrom = asOf.minusDays(rangeDays - 1L + WeeklyComparator.TREND_AVERAGE_DAYS - 1L);
        if (trendFrom.isBefore(from)) from = trendFrom;

        List<Card> cards = new ArrayList<>();
        List<WeekSeries> weekCompare = new ArrayList<>();
        List<TrendSeries> trends = new ArrayList<>();
        for (MetricDef def : MetricDef.ALL) {
            Map<LocalDate, Double> values = read(def, user.getId(), from, asOf);
            boolean connected = values != null;
            Map<LocalDate, Double> data = connected ? values : Map.of();
            cards.add(WeeklyComparator.compare(def, connected, data, weekStart, daysElapsed));
            weekCompare.add(WeeklyComparator.weekSeries(def, connected, data, weekStart, asOf));
            trends.add(WeeklyComparator.trend(def, connected, data, asOf, rangeDays));
        }
        return new Overview(weekStart.toString(), weekStart.plusDays(6).toString(), asOf.toString(), daysElapsed,
                asOf.equals(weekStart.plusDays(6)), rangeDays, cards, weekCompare, trends, goalSummary(user.getId()));
    }

    /** @return the daily values, or null when this metric isn't connected (or can't be read right now) */
    private Map<LocalDate, Double> read(MetricDef def, Long userId, LocalDate from, LocalDate to) {
        MetricSource source = sources.get(def.key());
        if (source == null || !source.configured() || !source.available()) return null;
        try {
            return source.daily(userId, from, to);
        } catch (Exception e) {
            log.debug("Metric '{}' couldn't be read: {}", def.key(), e.toString());
            return null;
        }
    }

    GoalSummary goalSummary(Long userId) {
        List<Goal> list = new ArrayList<>(goals.findByUserId(userId));
        list.sort(Comparator.comparing((Goal g) -> g.getStatus() == null ? 0 : g.getStatus().ordinal() == 2 ? 2 : 1)
                .thenComparing((Goal g) -> -(g.getProgress() == null ? 0 : g.getProgress()))
                .thenComparing(g -> g.getTitle() == null ? "" : g.getTitle(), String.CASE_INSENSITIVE_ORDER));
        int notStarted = 0, inProgress = 0, completed = 0;
        double total = 0;
        List<GoalItem> items = new ArrayList<>();
        for (Goal g : list) {
            int progress = g.getProgress() == null ? 0 : g.getProgress();
            total += progress;
            String status = g.getStatus() == null ? "NOT_STARTED" : g.getStatus().name();
            switch (status) {
                case "COMPLETED" -> completed++;
                case "IN_PROGRESS" -> inProgress++;
                default -> notStarted++;
            }
            if (items.size() < MAX_GOALS_SHOWN) {
                items.add(new GoalItem(g.getId(), g.getTitle(), progress, status, g.getDeadline() == null ? null : g.getDeadline().toString()));
            }
        }
        return new GoalSummary(List.copyOf(items), notStarted, inProgress, completed,
                list.isEmpty() ? null : WeeklyComparator.round1(total / list.size()));
    }

    // ================================================= weekly email
    public ReportPrefs prefs(String email, String tz) {
        User viewer = user(email);
        return prefsView(prefs.findByUserId(viewer.getId()).orElse(null), zone(tz));
    }

    public ReportPrefs updatePrefs(String email, Boolean enabled, String tz) {
        if (enabled == null) throw bad("Say whether you want the weekly email on or off.");
        if (enabled && !mailer.configured()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Email isn't set up on this server yet, so the weekly report can't be switched on.");
        }
        User viewer = user(email);
        ZoneId zone = zone(tz);
        ReportPreference saved = prefsService.upsert(viewer, enabled, zone.getId(), WeeklyComparator.weekStart(LocalDate.now(zone)));
        return prefsView(saved, zone);
    }

    public ReportPreview preview(String email, String tz) {
        User viewer = user(email);
        ReportComposer.Content content = reportFor(viewer, LocalDate.now(zone(tz)));
        return new ReportPreview(content.subject(), content.text(), content.html());
    }

    public String sendNow(String email, String tz) {
        if (!mailer.configured()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Email isn't set up on this server yet.");
        }
        User viewer = user(email);
        ZoneId zone = zone(tz);
        ReportPreference p = prefsService.upsert(viewer, null, zone.getId(), null);
        Instant now = Instant.now();
        if (!prefsService.claimManualSend(p.getId(), now, now.minus(MANUAL_COOLDOWN))) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "A report was just sent. Please wait a few minutes before sending another.");
        }
        try {
            mailer.send(viewer.getEmail(), reportFor(viewer, LocalDate.now(zone)));
        } catch (Exception e) {
            log.warn("Manual weekly report failed for user {}: {}", viewer.getId(), e.toString());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "We couldn't send the email right now. Please try again later.");
        }
        return "Report sent. Check your inbox.";
    }

    /** The report always covers the last finished week (Monday to Sunday) against the week before it. */
    private ReportComposer.Content reportFor(User user, LocalDate today) {
        LocalDate reportWeek = WeeklyComparator.weekStart(today).minusDays(7);
        Overview o = compute(user, reportWeek.plusDays(6), reportWeek, 7, 14);
        return ReportComposer.compose(user.getFullName(), reportWeek, o.cards(), o.goals(), baseUrl);
    }

    /**
     * Sends the weekly report to everyone who switched it on and whose local time has passed the send time this week.
     * A claim in the database makes sure each person gets at most one automatic report per week, even with several servers.
     *
     * @return how many reports were sent
     */
    public int sendDueReports(Instant now) {
        if (!mailer.configured()) return 0;
        int sent = 0;
        for (ReportPreference p : prefs.findByEnabledTrue()) {
            try {
                ZoneId zone = zone(p.getTimezone());
                LocalDateTime local = LocalDateTime.ofInstant(now, zone);
                LocalDate thisWeek = WeeklyComparator.weekStart(local.toLocalDate());
                LocalDateTime due = thisWeek.plusDays(reportDay.getValue() - 1L).atTime(reportHour, 0);
                if (local.isBefore(due)) continue;
                LocalDate previous = p.getLastSentWeekStart();
                if (!prefsService.claimWeek(p.getId(), thisWeek)) continue;
                User user = p.getUser();
                try {
                    mailer.send(user.getEmail(), reportFor(user, local.toLocalDate()));
                    sent++;
                } catch (Exception e) {
                    prefsService.releaseWeek(p.getId(), thisWeek, previous);
                    log.warn("Weekly report to user {} failed, will retry: {}", user.getId(), e.toString());
                }
            } catch (Exception e) {
                log.warn("Weekly report check failed for preference {}: {}", p.getId(), e.toString());
            }
        }
        return sent;
    }

    /** Nightly: save every user's goal progress so the week-over-week comparison has history. */
    public int recordSnapshots(LocalDate date) {
        int done = 0;
        for (User user : users.findAll()) {
            try {
                snapshots.record(user.getId(), date);
                done++;
            } catch (Exception e) {
                log.warn("Goal snapshot failed for user {}: {}", user.getId(), e.toString());
            }
        }
        return done;
    }

    // ================================================= helpers
    private ReportPrefs prefsView(ReportPreference p, ZoneId zone) {
        String tz = p != null && p.getTimezone() != null ? p.getTimezone() : zone.getId();
        String schedule = "Every " + reportDay.getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " around "
                + String.format(Locale.ROOT, "%02d:00", reportHour) + " (" + tz + ")";
        return new ReportPrefs(p != null && p.isEnabled(), tz,
                p == null || p.getLastSentWeekStart() == null ? null : p.getLastSentWeekStart().toString(),
                mailer.configured(), schedule);
    }

    private ZoneId zone(String tz) {
        try {
            if (tz != null && !tz.isBlank()) return ZoneId.of(tz.strip());
        } catch (DateTimeException ignored) { }
        return ZoneId.of(defaultZone);
    }

    private static DayOfWeek parseDay(String value) {
        try { return DayOfWeek.valueOf(value.strip().toUpperCase(Locale.ROOT)); }
        catch (RuntimeException e) { return DayOfWeek.MONDAY; }
    }

    private User user(String email) {
        return users.findByEmail(email).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Not found or unavailable to you."));
    }

    private ResponseStatusException bad(String text) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, text); }
}

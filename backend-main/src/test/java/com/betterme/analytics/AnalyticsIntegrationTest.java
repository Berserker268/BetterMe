package com.betterme.analytics;

import com.betterme.analytics.dto.AnalyticsViews.Card;
import com.betterme.analytics.dto.AnalyticsViews.Overview;
import com.betterme.analytics.dto.AnalyticsViews.ReportPrefs;
import com.betterme.analytics.model.GoalSnapshot;
import com.betterme.analytics.repository.GoalSnapshotRepository;
import com.betterme.analytics.repository.ReportPreferenceRepository;
import com.betterme.analytics.service.AnalyticsService;
import com.betterme.goal.model.Goal;
import com.betterme.goal.model.GoalStatus;
import com.betterme.goal.repository.GoalRepository;
import com.betterme.prayer.model.PrayerLog;
import com.betterme.prayer.model.PrayerName;
import com.betterme.prayer.repository.PrayerLogRepository;
import com.betterme.user.User;
import com.betterme.user.UserRepository;
import com.betterme.wisdom.DailyQuoteService;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import javax.sql.DataSource;
import java.sql.Date;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// Uses a disposable in-memory database, never the team's Supabase database. Email is mocked, so nothing is ever sent.
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:analytics;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver", "spring.datasource.username=sa",
        "spring.datasource.password=", "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.config.import=", "app.remember-me-key=analytics-test-only-key",
        "betterme.analytics.scheduling.enabled=false",
        "betterme.analytics.default-zone=UTC",
        "spring.mail.username=reports@test.local",
        "app.base-url=https://betterme.test",
        "betterme.analytics.sources.workouts.table=test_workouts",
        "betterme.analytics.sources.workouts.date-column=performed_on",
        "betterme.analytics.sources.workouts.value-column=duration_seconds",
        "betterme.analytics.sources.workouts.divisor=60",
        "betterme.analytics.sources.focus.table=focus_sessions",
        "betterme.analytics.sources.focus.date-column=started_on",
        "betterme.analytics.sources.focus.value-column=minutes"
})
@AutoConfigureMockMvc
class AnalyticsIntegrationTest {
    static final String TZ = "UTC";

    @Autowired AnalyticsService analytics;
    @Autowired UserRepository users;
    @Autowired GoalRepository goals;
    @Autowired GoalSnapshotRepository snapshots;
    @Autowired ReportPreferenceRepository prefs;
    @Autowired PrayerLogRepository prayerLogs;
    @Autowired DataSource dataSource;
    @Autowired MockMvc mvc;
    @MockitoBean JavaMailSender mailSender;
    @MockitoBean DailyQuoteService wisdom;
    JdbcTemplate jdbc;
    User a, b;
    LocalDate today, thisMonday, lastMonday;

    @BeforeEach
    void setup() {
        jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("create table if not exists test_workouts (id bigint auto_increment primary key, user_id bigint not null, performed_on date not null, duration_seconds int not null)");
        jdbc.execute("create table if not exists focus_sessions (id bigint auto_increment primary key, user_id bigint not null, started_on date not null, minutes int not null)");
        jdbc.execute("delete from test_workouts");
        jdbc.execute("delete from focus_sessions");
        prefs.deleteAll();
        snapshots.deleteAll();
        goals.deleteAll();
        prayerLogs.deleteAll();
        users.deleteAll();
        a = makeUser("Alice Rahman", "alice@test.local");
        b = makeUser("Bob", "bob@test.local");
        today = LocalDate.now(ZoneId.of(TZ));
        thisMonday = com.betterme.analytics.service.WeeklyComparator.weekStart(today);
        lastMonday = thisMonday.minusDays(7);
        when(mailSender.createMimeMessage()).thenAnswer(inv -> new MimeMessage((Session) null));
    }

    User makeUser(String name, String email) {
        User user = new User();
        user.setFullName(name);
        user.setEmail(email);
        user.setPasswordHash("test-only");
        return users.save(user);
    }

    void prayers(User who, LocalDate day, int count) {
        PrayerName[] all = PrayerName.values();
        for (int i = 0; i < count; i++) {
            PrayerLog row = new PrayerLog();
            row.setUser(who);
            row.setPrayerName(all[i].name());
            row.setPrayerDate(day);
            prayerLogs.save(row);
        }
    }

    void workout(User who, LocalDate day, int seconds) {
        jdbc.update("insert into test_workouts (user_id, performed_on, duration_seconds) values (?, ?, ?)", who.getId(), Date.valueOf(day), seconds);
    }

    void focus(User who, LocalDate day, int minutes) {
        jdbc.update("insert into focus_sessions (user_id, started_on, minutes) values (?, ?, ?)", who.getId(), Date.valueOf(day), minutes);
    }

    Goal goal(User who, String title, int progress, GoalStatus status) {
        Goal g = new Goal();
        g.setUser(who);
        g.setTitle(title);
        g.setProgress(progress);
        g.setStatus(status);
        return goals.save(g);
    }

    void snapshot(User who, LocalDate day, double avg) {
        GoalSnapshot s = new GoalSnapshot();
        s.setUser(who);
        s.setSnapshotDate(day);
        s.setAvgProgress(avg);
        s.setTotalGoals(2);
        snapshots.save(s);
    }

    /** Alice: Monday this week vs Monday last week (Monday is always inside the compared days). */
    void seedAlice() {
        prayers(a, thisMonday, 5);
        prayers(a, lastMonday, 3);
        workout(a, thisMonday, 2400);
        workout(a, lastMonday, 1200);
        workout(b, thisMonday, 6000);
        focus(a, thisMonday, 90);
        focus(a, lastMonday, 100);
        goal(a, "Run a 5k", 40, GoalStatus.IN_PROGRESS);
        goal(a, "Read more", 60, GoalStatus.IN_PROGRESS);
        snapshot(a, lastMonday, 30.0);
    }

    static Card card(Overview o, String key) {
        return o.cards().stream().filter(c -> c.key().equals(key)).findFirst().orElseThrow();
    }

    // ---------------- overview ----------------
    @Test
    void comparesThisWeekWithTheSameDaysLastWeek() {
        seedAlice();
        Overview o = analytics.overview(a.getEmail(), TZ, null);
        assertEquals(thisMonday.toString(), o.weekStart());
        assertEquals(5, o.cards().size());

        Card prayers = card(o, "prayers");
        assertEquals(5.0, prayers.current(), 0.0001);
        assertEquals(3.0, prayers.previous(), 0.0001);
        assertEquals(66.7, prayers.changePercent(), 0.0001);
        assertEquals("UP", prayers.direction());

        Card workouts = card(o, "workouts");
        assertEquals(40.0, workouts.current(), 0.0001);   // 2400 s -> minutes
        assertEquals(20.0, workouts.previous(), 0.0001);
        assertEquals(100.0, workouts.changePercent(), 0.0001);

        Card focus = card(o, "focus");
        assertTrue(focus.connected());
        assertEquals(90.0, focus.current(), 0.0001);
        assertEquals(-10.0, focus.changePercent(), 0.0001);
        assertEquals("DOWN", focus.direction());

        assertTrue(card(o, "challenges").connected());
        assertEquals(0, card(o, "challenges").current());
    }

    @Test
    void goalProgressComesFromDailySnapshots() {
        seedAlice();
        Card goals = card(analytics.overview(a.getEmail(), TZ, null), "goals");
        assertTrue(goals.connected());
        assertEquals(50.0, goals.current(), 0.0001);   // (40 + 60) / 2, saved as today's snapshot
        assertEquals(30.0, goals.previous(), 0.0001);  // last Monday's snapshot, carried forward
        assertEquals(20.0, goals.change(), 0.0001);
        assertEquals("UP", goals.direction());
    }

    @Test
    void aFirstVisitHasNothingEarlierToCompareYet() {
        goal(a, "Run a 5k", 40, GoalStatus.IN_PROGRESS);
        Card goals = card(analytics.overview(a.getEmail(), TZ, null), "goals");
        assertEquals(40.0, goals.current(), 0.0001);
        assertNull(goals.previous());
        assertNull(goals.change());
        assertTrue(goals.note().contains("No earlier week"));
    }

    @Test
    void everyVisitKeepsExactlyOneSnapshotForToday() {
        goal(a, "Run a 5k", 40, GoalStatus.IN_PROGRESS);
        analytics.overview(a.getEmail(), TZ, null);
        analytics.overview(a.getEmail(), TZ, null);
        assertEquals(1, snapshots.count());
        GoalSnapshot s = snapshots.findByUserIdAndSnapshotDate(a.getId(), today).orElseThrow();
        assertEquals(40.0, s.getAvgProgress(), 0.0001);
        assertEquals(1, s.getTotalGoals());
    }

    @Test
    void recordsSnapshotsForEveryone() {
        goal(a, "Run a 5k", 40, GoalStatus.IN_PROGRESS);
        assertEquals(2, analytics.recordSnapshots(today));
        assertEquals(2, snapshots.count());
        assertNull(snapshots.findByUserIdAndSnapshotDate(b.getId(), today).orElseThrow().getAvgProgress()); // Bob has no goals
    }

    @Test
    void chartSeriesCoverTheWeekAndTheRange() {
        seedAlice();
        Overview o = analytics.overview(a.getEmail(), TZ, 14);
        var week = o.weekCompare().stream().filter(s -> s.key().equals("prayers")).findFirst().orElseThrow();
        assertEquals(7, week.labels().size());
        assertEquals(5.0, week.current().get(0), 0.0001);
        assertEquals(3.0, week.previous().get(0), 0.0001);
        var trend = o.trends().stream().filter(s -> s.key().equals("workouts")).findFirst().orElseThrow();
        assertEquals(14, trend.dates().size());
        assertEquals(today.toString(), trend.dates().get(13));
    }

    @Test
    void goalSummaryListsGoalsAndStatusCounts() {
        seedAlice();
        goal(a, "Done goal", 100, GoalStatus.COMPLETED);
        var summary = analytics.overview(a.getEmail(), TZ, null).goals();
        assertEquals(3, summary.goals().size());
        assertEquals(2, summary.inProgress());
        assertEquals(1, summary.completed());
        assertEquals(0, summary.notStarted());
        assertEquals(66.7, summary.averageProgress(), 0.0001);
        assertEquals("COMPLETED", summary.goals().get(2).status()); // finished goals are listed last
    }

    @Test
    void usersOnlySeeTheirOwnNumbers() {
        seedAlice();
        Overview bob = analytics.overview(b.getEmail(), TZ, null);
        assertEquals(0.0, card(bob, "prayers").current(), 0.0001);
        assertEquals(0.0, card(bob, "focus").current(), 0.0001);
        assertEquals(100.0, card(bob, "workouts").current(), 0.0001); // Bob's own 6000 s
        assertNull(card(bob, "goals").current());
        assertEquals(0, bob.goals().goals().size());
    }

    @Test
    void rangeMustBeOneOfTheOfferedChoices() {
        assertThrows(ResponseStatusException.class, () -> analytics.overview(a.getEmail(), TZ, 7));
        assertThrows(ResponseStatusException.class, () -> analytics.overview(a.getEmail(), TZ, 1000));
        for (int range : new int[]{14, 30, 90}) assertEquals(range, analytics.overview(a.getEmail(), TZ, range).rangeDays());
    }

    // ---------------- weekly email ----------------
    @Test
    void theWeeklyEmailCanBeSwitchedOnAndOff() {
        assertFalse(analytics.prefs(a.getEmail(), TZ).enabled());
        ReportPrefs on = analytics.updatePrefs(a.getEmail(), true, TZ);
        assertTrue(on.enabled());
        assertTrue(on.mailConfigured());
        assertEquals(thisMonday.toString(), on.lastSentWeek()); // this week is skipped, the first report is the next one
        assertTrue(on.schedule().contains("Monday"));
        assertFalse(analytics.updatePrefs(a.getEmail(), false, TZ).enabled());
        assertFalse(analytics.prefs(b.getEmail(), TZ).enabled());
        assertEquals(1, prefs.count());
    }

    @Test
    void sendNowEmailsTheLastFinishedWeekAndIsRateLimited() throws Exception {
        seedAlice();
        assertEquals("Report sent. Check your inbox.", analytics.sendNow(a.getEmail(), TZ));
        ArgumentCaptor<MimeMessage> sent = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender, times(1)).send(sent.capture());
        assertEquals(a.getEmail(), sent.getValue().getAllRecipients()[0].toString());
        assertTrue(sent.getValue().getSubject().startsWith("Your BetterMe week: "));

        ResponseStatusException tooSoon = assertThrows(ResponseStatusException.class, () -> analytics.sendNow(a.getEmail(), TZ));
        assertEquals(429, tooSoon.getStatusCode().value());
        verify(mailSender, times(1)).send(any(MimeMessage.class));
        assertEquals("Report sent. Check your inbox.", analytics.sendNow(b.getEmail(), TZ)); // limits are per person
    }

    @Test
    void aFailedManualSendIsReportedKindly() {
        doThrow(new MailSendException("smtp down")).when(mailSender).send(any(MimeMessage.class));
        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> analytics.sendNow(a.getEmail(), TZ));
        assertEquals(502, e.getStatusCode().value());
        assertFalse(e.getReason().contains("smtp"));
    }

    @Test
    void theHourlyJobSendsOncePerWeekToPeopleWhoSwitchedItOn() {
        analytics.updatePrefs(a.getEmail(), true, TZ); // Bob never turns it on
        LocalDate nextMonday = thisMonday.plusDays(7);
        Instant tooEarly = nextMonday.atTime(7, 59).toInstant(ZoneOffset.UTC);
        Instant due = nextMonday.atTime(9, 0).toInstant(ZoneOffset.UTC);

        assertEquals(0, analytics.sendDueReports(today.atStartOfDay().toInstant(ZoneOffset.UTC))); // this week was skipped on enabling
        assertEquals(0, analytics.sendDueReports(tooEarly));
        assertEquals(1, analytics.sendDueReports(due));
        assertEquals(0, analytics.sendDueReports(due.plusSeconds(300)));          // already sent this week
        verify(mailSender, times(1)).send(any(MimeMessage.class));
        assertEquals(1, analytics.sendDueReports(nextMonday.plusDays(7).atTime(8, 0).toInstant(ZoneOffset.UTC))); // the week after
        verify(mailSender, times(2)).send(any(MimeMessage.class));
    }

    @Test
    void aFailedAutomaticSendIsRetriedNextRun() {
        analytics.updatePrefs(a.getEmail(), true, TZ);
        Instant due = thisMonday.plusDays(7).atTime(9, 0).toInstant(ZoneOffset.UTC);
        doThrow(new MailSendException("smtp down")).doNothing().when(mailSender).send(any(MimeMessage.class));
        assertEquals(0, analytics.sendDueReports(due));
        assertEquals(1, analytics.sendDueReports(due.plusSeconds(3600)));
        verify(mailSender, times(2)).send(any(MimeMessage.class));
    }

    @Test
    void switchedOffMeansNothingIsSent() {
        analytics.updatePrefs(a.getEmail(), true, TZ);
        analytics.updatePrefs(a.getEmail(), false, TZ);
        assertEquals(0, analytics.sendDueReports(thisMonday.plusDays(7).atTime(9, 0).toInstant(ZoneOffset.UTC)));
        verify(mailSender, never()).send(any(MimeMessage.class));
    }

    @Test
    void previewShowsTheReportWithoutSendingAnything() {
        seedAlice();
        var preview = analytics.preview(a.getEmail(), TZ);
        assertTrue(preview.subject().startsWith("Your BetterMe week: "));
        assertTrue(preview.text().startsWith("Hi Alice,"));
        assertTrue(preview.html().contains("<table"));
        verify(mailSender, never()).send(any(MimeMessage.class));
    }

    // ---------------- web layer ----------------
    @Test
    void pagesAndApiNeedLogin() throws Exception {
        mvc.perform(get("/analytics")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/analytics/api/overview")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/analytics/api/report")).andExpect(status().is3xxRedirection());
    }

    @Test
    void pageRendersWithTheChartLibrary() throws Exception {
        mvc.perform(get("/analytics").with(user(a.getEmail())))
                .andExpect(status().isOk())
                .andExpect(view().name("analytics"))
                .andExpect(content().string(containsString("csrf-token")))
                .andExpect(content().string(containsString("chart.umd.js")));
    }

    @Test
    void overviewEndpointReturnsTheFiveAreas() throws Exception {
        seedAlice();
        mvc.perform(get("/analytics/api/overview").param("tz", TZ).param("range", "30").with(user(a.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cards.length()").value(5))
                .andExpect(jsonPath("$.cards[3].key").value("prayers"))
                .andExpect(jsonPath("$.cards[3].current").value(5.0))
                .andExpect(jsonPath("$.weekCompare.length()").value(5))
                .andExpect(jsonPath("$.trends[0].dates.length()").value(30))
                .andExpect(jsonPath("$.goals.goals.length()").value(2));
        mvc.perform(get("/analytics/api/overview").param("range", "7").with(user(a.getEmail())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Choose 14, 30 or 90 days."));
    }

    @Test
    void reportEndpointsNeedCsrfAndWork() throws Exception {
        String body = "{\"enabled\":true,\"tz\":\"UTC\"}";
        mvc.perform(put("/analytics/api/report").with(user(a.getEmail()))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());
        mvc.perform(put("/analytics/api/report").with(user(a.getEmail())).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(true))
                .andExpect(jsonPath("$.mailConfigured").value(true));
        mvc.perform(get("/analytics/api/report").param("tz", TZ).with(user(a.getEmail())))
                .andExpect(jsonPath("$.enabled").value(true));
        mvc.perform(get("/analytics/api/report").param("tz", TZ).with(user(b.getEmail())))
                .andExpect(jsonPath("$.enabled").value(false));
        mvc.perform(put("/analytics/api/report").with(user(a.getEmail())).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"tz\":\"UTC\"}"))
                .andExpect(status().isBadRequest());

        mvc.perform(get("/analytics/api/report/preview").param("tz", TZ).with(user(a.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subject").value(startsWith("Your BetterMe week:")))
                .andExpect(jsonPath("$.html").value(containsString("<table")));

        mvc.perform(post("/analytics/api/report/send").with(user(a.getEmail()))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"tz\":\"UTC\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/analytics/api/report/send").with(user(a.getEmail())).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"tz\":\"UTC\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Report sent. Check your inbox."));
        mvc.perform(post("/analytics/api/report/send").with(user(a.getEmail())).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"tz\":\"UTC\"}"))
                .andExpect(status().isTooManyRequests());
    }
}

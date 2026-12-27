package com.betterme.home;

import com.betterme.fitness.model.Workout;
import com.betterme.fitness.repository.WorkoutRepository;
import com.betterme.goal.model.Goal;
import com.betterme.goal.model.GoalStatus;
import com.betterme.goal.repository.GoalRepository;
import com.betterme.journal.model.JournalEntry;
import com.betterme.journal.repository.JournalEntryRepository;
import com.betterme.notification.model.Notification;
import com.betterme.notification.repository.NotificationRepository;
import com.betterme.pet.repository.VirtualPetRepository;
import com.betterme.prayer.model.PrayerLog;
import com.betterme.prayer.repository.PrayerLogRepository;
import com.betterme.rewards.model.PartnershipStatus;
import com.betterme.rewards.repository.AccountabilityPartnershipRepository;
import com.betterme.rewards.repository.PartnershipCheckInRepository;
import com.betterme.rewards.repository.PartnershipProgressRepository;
import com.betterme.rewards.repository.UserBadgeRepository;
import com.betterme.rewards.repository.UserProgressRepository;
import com.betterme.rewards.repository.XpTransactionRepository;
import com.betterme.rewards.service.AccountabilityService;
import com.betterme.rewards.service.SharedCheckInService;
import com.betterme.rewards.service.XpService;
import com.betterme.user.User;
import com.betterme.user.UserRepository;
import com.betterme.wisdom.DailyQuoteService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// Disposable in-memory H2 DB (PostgreSQL mode) — never touches Supabase.
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:homedashboard;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.config.import=",
        "app.remember-me-key=homedashboard-test-only-key"
})
@AutoConfigureMockMvc
class HomeDashboardIntegrationTest {

    private static final String SECRET_JOURNAL = "ULTRA_SECRET_DIARY_TEXT_XYZ_991";

    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired GoalRepository goals;
    @Autowired JournalEntryRepository journals;
    @Autowired WorkoutRepository workouts;
    @Autowired PrayerLogRepository prayers;
    @Autowired NotificationRepository notifications;
    @Autowired VirtualPetRepository pets;
    @Autowired PartnershipCheckInRepository checkIns;
    @Autowired PartnershipProgressRepository partnershipProgress;
    @Autowired AccountabilityPartnershipRepository partnerships;
    @Autowired XpTransactionRepository xpTransactions;
    @Autowired UserBadgeRepository userBadges;
    @Autowired UserProgressRepository userProgress;
    @Autowired XpService xpService;
    @Autowired AccountabilityService accountabilityService;
    @Autowired SharedCheckInService sharedCheckInService;
    @MockitoBean DailyQuoteService wisdom;

    User alice, bob;

    @BeforeEach
    void setup() {
        checkIns.deleteAll();
        partnershipProgress.deleteAll();
        partnerships.deleteAll();
        pets.deleteAll();
        notifications.deleteAll();
        prayers.deleteAll();
        workouts.deleteAll();
        journals.deleteAll();
        goals.deleteAll();
        xpTransactions.deleteAll();
        userBadges.deleteAll();
        userProgress.deleteAll();
        users.deleteAll();

        alice = makeUser("Alice Rahman", "alice@home.test");
        bob = makeUser("Bob Karim", "bob@home.test");
        when(wisdom.random()).thenReturn(new DailyQuoteService.Quote("Begin gently.", "Test"));
    }

    private User makeUser(String name, String email) {
        User u = new User();
        u.setFullName(name);
        u.setEmail(email);
        u.setPasswordHash("test-only");
        return users.save(u);
    }

    @Test
    void dashboardRequiresAuthAndRendersEmptyNewUserState() throws Exception {
        mvc.perform(get("/home")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/home/api")).andExpect(status().is3xxRedirection());

        mvc.perform(get("/home").with(user(alice.getEmail())))
                .andExpect(status().isOk())
                .andExpect(view().name("home"))
                .andExpect(content().string(containsString("name=\"_csrf\"")))
                .andExpect(content().string(containsString("home-pet-emblem")))
                .andExpect(content().string(containsString("home-partner-body")))
                .andExpect(content().string(containsString("home-snapshot-grid")));

        mvc.perform(get("/home/api").with(user(alice.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName", is("Alice")))
                .andExpect(jsonPath("$.goalCount", is(0)))
                .andExpect(jsonPath("$.completedGoalCount", is(0)))
                .andExpect(jsonPath("$.journal.writtenToday", is(false)))
                .andExpect(jsonPath("$.journal.totalEntries", is(0)))
                .andExpect(jsonPath("$.fitness.workoutsLast7Days", is(0)))
                .andExpect(jsonPath("$.prayersLoggedToday", is(0)))
                .andExpect(jsonPath("$.unreadNotifications", is(0)))
                .andExpect(jsonPath("$.pet.name", is("Ember")))
                .andExpect(jsonPath("$.pet.stage", is("EGG")))
                .andExpect(jsonPath("$.partner.hasActivePartner", is(false)));
    }

    @Test
    void dashboardAggregatesRealUserDataProtectsJournalPrivacyAndIsolatesUsers() throws Exception {
        LocalDate today = LocalDate.now();

        // Goals: 1 completed, 1 overdue priority, 1 upcoming priority
        Goal doneGoal = new Goal();
        doneGoal.setUser(alice);
        doneGoal.setTitle("Finish setup");
        doneGoal.setProgress(100);
        doneGoal.setStatus(GoalStatus.COMPLETED);
        goals.save(doneGoal);

        Goal overdueGoal = new Goal();
        overdueGoal.setUser(alice);
        overdueGoal.setTitle("Ship report");
        overdueGoal.setProgress(40);
        overdueGoal.setStatus(GoalStatus.IN_PROGRESS);
        overdueGoal.setDeadline(today.minusDays(1));
        goals.save(overdueGoal);

        Goal nextGoal = new Goal();
        nextGoal.setUser(alice);
        nextGoal.setTitle("Read book");
        nextGoal.setProgress(20);
        nextGoal.setStatus(GoalStatus.NOT_STARTED);
        nextGoal.setDeadline(today.plusDays(2));
        goals.save(nextGoal);

        // Private journal entry (content must NEVER appear on /home or /home/api)
        JournalEntry entry = new JournalEntry();
        entry.setUser(alice);
        entry.setEntryDate(today);
        entry.setTitle("Private Title " + SECRET_JOURNAL);
        entry.setText(SECRET_JOURNAL);
        entry.setMood("Calm");
        entry.setPrivateNote(true);
        journals.save(entry);

        // Fitness workout (30 minutes today)
        Workout workout = new Workout();
        workout.setUser(alice);
        workout.setTitle("Morning run");
        workout.setPerformedOn(today);
        workout.setDurationSeconds(1800);
        workouts.save(workout);

        // Prayer log today
        PrayerLog prayer = new PrayerLog();
        prayer.setUser(alice);
        prayer.setPrayerDate(today);
        prayer.setPrayerName("FAJR");
        prayers.save(prayer);

        // Unread notification
        Notification notif = new Notification();
        notif.setUser(alice);
        notif.setType("GOAL");
        notif.setMessage("Goal reminder");
        notif.setRead(false);
        notifications.save(notif);

        // Award XP >= 100 to verify pet snapshot evolves to HATCHLING and badge appears
        xpService.awardXp(alice.getEmail(), "GOAL_COMPLETED", "GOAL_1", 100);

        // Active partnership + Bob checks in
        accountabilityService.sendInvitation(alice.getEmail(), bob.getEmail());
        Long pid = partnerships.findByRecipientIdAndStatus(bob.getId(), PartnershipStatus.PENDING).getFirst().getId();
        accountabilityService.respondToInvitation(bob.getEmail(), pid, true);
        sharedCheckInService.checkIn(pid, bob.getEmail());

        // Verify Alice's dashboard HTML and JSON never leak private journal content
        mvc.perform(get("/home").with(user(alice.getEmail())))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Written today")))
                .andExpect(content().string(containsString("Bob Karim")))
                .andExpect(content().string(not(containsString(SECRET_JOURNAL))));

        mvc.perform(get("/home/api").with(user(alice.getEmail())))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(SECRET_JOURNAL))))
                .andExpect(jsonPath("$.goalCount", is(3)))
                .andExpect(jsonPath("$.completedGoalCount", is(1)))
                .andExpect(jsonPath("$.priorityGoals", hasSize(2)))
                .andExpect(jsonPath("$.priorityGoals[0].title", is("Ship report")))
                .andExpect(jsonPath("$.priorityGoals[0].overdue", is(true)))
                .andExpect(jsonPath("$.journal.writtenToday", is(true)))
                .andExpect(jsonPath("$.journal.totalEntries", is(1)))
                .andExpect(jsonPath("$.fitness.workedOutToday", is(true)))
                .andExpect(jsonPath("$.fitness.workoutsLast7Days", is(1)))
                .andExpect(jsonPath("$.fitness.minutesLast7Days", is(30)))
                .andExpect(jsonPath("$.prayersLoggedToday", is(1)))
                .andExpect(jsonPath("$.unreadNotifications", is(1)))
                .andExpect(jsonPath("$.pet.stage", is("HATCHLING")))
                .andExpect(jsonPath("$.betterThanYesterday.todayScore", is(75)))
                .andExpect(jsonPath("$.betterThanYesterday.delta", is(75)))
                .andExpect(jsonPath("$.partner.hasActivePartner", is(true)))
                .andExpect(jsonPath("$.partner.partnerName", is("Bob Karim")))
                .andExpect(jsonPath("$.partner.viewerCheckedInToday", is(false)))
                .andExpect(jsonPath("$.partner.partnerCheckedInToday", is(true)));

        // Alice can check in directly using the dashboard's shared check-in endpoint
        mvc.perform(post("/api/rewards/partnerships/" + pid + "/check-in")
                        .with(user(alice.getEmail())).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bothCheckedIn", is(true)))
                .andExpect(jsonPath("$.currentStreak", is(1)));

        // Bob's dashboard does not leak Alice's private goals, journal, fitness, or notifications
        mvc.perform(get("/home/api").with(user(bob.getEmail())))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(SECRET_JOURNAL))))
                .andExpect(jsonPath("$.goalCount", is(0)))
                .andExpect(jsonPath("$.journal.totalEntries", is(0)))
                .andExpect(jsonPath("$.fitness.workoutsLast7Days", is(0)))
                .andExpect(jsonPath("$.unreadNotifications", is(0)))
                .andExpect(jsonPath("$.partner.bothCheckedInToday", is(true)))
                .andExpect(jsonPath("$.partner.sharedStreak", is(1)));
    }
}

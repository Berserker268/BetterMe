package com.betterme.rewards;

import com.betterme.notification.repository.NotificationRepository;
import com.betterme.rewards.model.AccountabilityPartnership;
import com.betterme.rewards.model.PartnershipCheckIn;
import com.betterme.rewards.model.PartnershipProgress;
import com.betterme.rewards.model.PartnershipStatus;
import com.betterme.rewards.repository.AccountabilityPartnershipRepository;
import com.betterme.rewards.repository.PartnershipCheckInRepository;
import com.betterme.rewards.repository.PartnershipProgressRepository;
import com.betterme.rewards.repository.UserBadgeRepository;
import com.betterme.rewards.repository.UserProgressRepository;
import com.betterme.rewards.repository.XpTransactionRepository;
import com.betterme.rewards.service.AccountabilityService;
import com.betterme.rewards.service.PartnerMissedCheckInService;
import com.betterme.rewards.service.SharedCheckInService;
import com.betterme.rewards.service.XpService;
import com.betterme.social.model.Friendship;
import com.betterme.social.repository.FriendshipRepository;
import com.betterme.user.User;
import com.betterme.user.UserRepository;
import com.betterme.wisdom.DailyQuoteService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// Uses a disposable in-memory database, never the team's Supabase/PostgreSQL database.
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:accountability;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.config.import=",
        "app.remember-me-key=accountability-test-only-key"
})
@AutoConfigureMockMvc
class AccountabilityIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired AccountabilityPartnershipRepository partnerships;
    @Autowired PartnershipProgressRepository progressRepo;
    @Autowired PartnershipCheckInRepository checkIns;
    @Autowired UserProgressRepository userProgress;
    @Autowired XpTransactionRepository xpTransactions;
    @Autowired UserBadgeRepository userBadges;
    @Autowired NotificationRepository notifications;
    @Autowired FriendshipRepository friendships;
    @Autowired AccountabilityService accountabilityService;
    @Autowired SharedCheckInService sharedCheckInService;
    @Autowired PartnerMissedCheckInService missedCheckInService;
    @Autowired XpService xpService;
    @MockitoBean DailyQuoteService wisdom;

    User alice, bob, charlie;

    @BeforeEach
    void setup() {
        checkIns.deleteAll();
        progressRepo.deleteAll();
        partnerships.deleteAll();
        friendships.deleteAll();
        notifications.deleteAll();
        xpTransactions.deleteAll();
        userBadges.deleteAll();
        userProgress.deleteAll();
        users.deleteAll();

        alice = makeUser("Alice", "alice@test.local");
        bob = makeUser("Bob", "bob@test.local");
        charlie = makeUser("Charlie", "charlie@test.local");
        when(wisdom.random()).thenReturn(new DailyQuoteService.Quote("Keep going.", "Test"));
    }

    private User makeUser(String name, String email) {
        User u = new User();
        u.setFullName(name);
        u.setEmail(email);
        u.setPasswordHash("test-only");
        return users.save(u);
    }

    private Long createActivePartnership(User requester, User recipient) {
        accountabilityService.sendInvitation(requester.getEmail(), recipient.getEmail());
        Long id = partnerships.findByRecipientIdAndStatus(recipient.getId(), PartnershipStatus.PENDING)
                .getFirst().getId();
        accountabilityService.respondToInvitation(recipient.getEmail(), id, true);
        return id;
    }

    @Test
    void unauthenticatedRequestsRedirectAndMutationsRequireCsrf() throws Exception {
        mvc.perform(get("/rewards")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/api/rewards/partnerships/sent")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/api/rewards/partnerships/invitations")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/api/rewards/partnerships/active")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/api/rewards/partnerships/past")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/api/rewards/partnerships/1/check-in")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/api/rewards/partnerships/1/check-ins")).andExpect(status().is3xxRedirection());

        mvc.perform(post("/api/rewards/partnerships/invite")
                        .with(user(alice.getEmail()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"recipientEmail\":\"bob@test.local\"}"))
                .andExpect(status().isForbidden());

        mvc.perform(post("/api/rewards/partnerships/1/respond")
                        .with(user(bob.getEmail()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accept\":true}"))
                .andExpect(status().isForbidden());

        mvc.perform(post("/api/rewards/partnerships/1/check-in")
                        .with(user(alice.getEmail())))
                .andExpect(status().isForbidden());

        mvc.perform(delete("/api/rewards/partnerships/1")
                        .with(user(alice.getEmail())))
                .andExpect(status().isForbidden());

        mvc.perform(get("/rewards").with(user(alice.getEmail())))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("accountability-hub")))
                .andExpect(content().string(containsString("sentInvitationsContainer")))
                .andExpect(content().string(containsString("endPartnershipDialog")))
                .andExpect(content().string(containsString("name=\"_csrf\"")))
                .andExpect(content().string(containsString("v=training-arc-6")));
    }

    @Test
    void inviteSentReceivedValidationAndDuplicateGuards() throws Exception {
        // Blank, invalid, self, unknown, and wrong-case emails
        mvc.perform(post("/api/rewards/partnerships/invite")
                        .with(user(alice.getEmail())).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"recipientEmail\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").exists());

        mvc.perform(post("/api/rewards/partnerships/invite")
                        .with(user(alice.getEmail())).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"recipientEmail\":\"not-an-email\"}"))
                .andExpect(status().isBadRequest());

        mvc.perform(post("/api/rewards/partnerships/invite")
                        .with(user(alice.getEmail())).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"recipientEmail\":\"alice@test.local\"}"))
                .andExpect(status().isBadRequest());

        mvc.perform(post("/api/rewards/partnerships/invite")
                        .with(user(alice.getEmail())).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"recipientEmail\":\"missing@test.local\"}"))
                .andExpect(status().isNotFound());

        // Exact trimmed matching: wrong casing does not match bob@test.local
        mvc.perform(post("/api/rewards/partnerships/invite")
                        .with(user(alice.getEmail())).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"recipientEmail\":\"BOB@test.local\"}"))
                .andExpect(status().isNotFound());

        // Trimmed exact email succeeds
        mvc.perform(post("/api/rewards/partnerships/invite")
                        .with(user(alice.getEmail())).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"recipientEmail\":\"  bob@test.local  \"}"))
                .andExpect(status().isOk());

        // Sent invitations expose recipient fields cleanly
        mvc.perform(get("/api/rewards/partnerships/sent").with(user(alice.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].recipientName", is("Bob")))
                .andExpect(jsonPath("$[0].recipientEmail", is("bob@test.local")))
                .andExpect(jsonPath("$[0].status", is("PENDING")));

        // Received invitations expose requester fields cleanly
        mvc.perform(get("/api/rewards/partnerships/invitations").with(user(bob.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].requesterName", is("Alice")))
                .andExpect(jsonPath("$[0].requesterEmail", is("alice@test.local")));

        // Duplicate forward & reverse pending invites rejected with 409
        mvc.perform(post("/api/rewards/partnerships/invite")
                        .with(user(alice.getEmail())).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"recipientEmail\":\"bob@test.local\"}"))
                .andExpect(status().isConflict());

        mvc.perform(post("/api/rewards/partnerships/invite")
                        .with(user(bob.getEmail())).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"recipientEmail\":\"alice@test.local\"}"))
                .andExpect(status().isConflict());

        // Omitting accept in decision payload returns 400 and does NOT silently reject
        Long inviteId = partnerships.findAll().getFirst().getId();
        mvc.perform(post("/api/rewards/partnerships/" + inviteId + "/respond")
                        .with(user(bob.getEmail())).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());

        assertEquals(PartnershipStatus.PENDING, partnerships.findById(inviteId).orElseThrow().getStatus());
    }

    @Test
    void rejectionPreservesRecordAndAllowsReinvitation() throws Exception {
        accountabilityService.sendInvitation(alice.getEmail(), bob.getEmail());
        Long firstId = partnerships.findAll().getFirst().getId();

        mvc.perform(post("/api/rewards/partnerships/" + firstId + "/respond")
                        .with(user(bob.getEmail())).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accept\":false}"))
                .andExpect(status().isOk());

        AccountabilityPartnership rejected = partnerships.findById(firstId).orElseThrow();
        assertEquals(PartnershipStatus.REJECTED, rejected.getStatus());
        assertNotNull(rejected.getRespondedAt());

        mvc.perform(get("/api/rewards/partnerships/sent").with(user(alice.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(get("/api/rewards/partnerships/invitations").with(user(bob.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        // Alice can re-invite Bob after rejection
        mvc.perform(post("/api/rewards/partnerships/invite")
                        .with(user(alice.getEmail())).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"recipientEmail\":\"bob@test.local\"}"))
                .andExpect(status().isOk());
        assertEquals(2, partnerships.count());
    }

    @Test
    void acceptingInvitationAutoRejectsCompetingPendingInvitesAndPreservesRecords() throws Exception {
        User dave = makeUser("Dave", "dave@test.local");

        accountabilityService.sendInvitation(alice.getEmail(), bob.getEmail());
        accountabilityService.sendInvitation(charlie.getEmail(), bob.getEmail());
        accountabilityService.sendInvitation(alice.getEmail(), dave.getEmail());

        Long aliceBobId = partnerships.findByRequesterIdAndStatus(alice.getId(), PartnershipStatus.PENDING)
                .stream().filter(p -> p.getRecipient().getId().equals(bob.getId()))
                .findFirst().orElseThrow().getId();
        Long charlieBobId = partnerships.findByRequesterIdAndStatus(charlie.getId(), PartnershipStatus.PENDING)
                .getFirst().getId();
        Long aliceDaveId = partnerships.findByRecipientIdAndStatus(dave.getId(), PartnershipStatus.PENDING)
                .getFirst().getId();

        mvc.perform(post("/api/rewards/partnerships/" + aliceBobId + "/respond")
                        .with(user(bob.getEmail())).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accept\":true}"))
                .andExpect(status().isOk());

        assertEquals(PartnershipStatus.ACCEPTED, partnerships.findById(aliceBobId).orElseThrow().getStatus());

        // Competing invitations involving either Alice or Bob are preserved as REJECTED
        AccountabilityPartnership charlieBob = partnerships.findById(charlieBobId).orElseThrow();
        AccountabilityPartnership aliceDave = partnerships.findById(aliceDaveId).orElseThrow();
        assertEquals(PartnershipStatus.REJECTED, charlieBob.getStatus());
        assertNotNull(charlieBob.getRespondedAt());
        assertEquals(PartnershipStatus.REJECTED, aliceDave.getStatus());
        assertNotNull(aliceDave.getRespondedAt());
        assertEquals(3, partnerships.count());

        // Trying to accept an auto-rejected invitation returns 409
        mvc.perform(post("/api/rewards/partnerships/" + charlieBobId + "/respond")
                        .with(user(bob.getEmail())).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accept\":true}"))
                .andExpect(status().isConflict());

        // Both Alice and Bob see each other as active
        mvc.perform(get("/api/rewards/partnerships/active").with(user(alice.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].partnerEmail", is("bob@test.local")));

        mvc.perform(get("/api/rewards/partnerships/active").with(user(bob.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].partnerEmail", is("alice@test.local")));

        // Seeded competing pending invite cannot result in a second active partnership
        AccountabilityPartnership rogue = new AccountabilityPartnership();
        rogue.setRequester(charlie);
        rogue.setRecipient(alice);
        rogue.setStatus(PartnershipStatus.PENDING);
        rogue = partnerships.save(rogue);

        mvc.perform(post("/api/rewards/partnerships/" + rogue.getId() + "/respond")
                        .with(user(alice.getEmail())).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accept\":true}"))
                .andExpect(status().isConflict());
    }

    @Test
    void sharedCheckInLifecycleDuplicatePreventionAndHistory() throws Exception {
        Long partnershipId = createActivePartnership(alice, bob);

        mvc.perform(get("/api/rewards/partnerships/" + partnershipId + "/check-in").with(user(alice.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.viewerCheckedIn", is(false)))
                .andExpect(jsonPath("$.partnerCheckedIn", is(false)))
                .andExpect(jsonPath("$.bothCheckedIn", is(false)))
                .andExpect(jsonPath("$.currentStreak", is(0)))
                .andExpect(jsonPath("$.longestStreak", is(0)));

        mvc.perform(get("/api/rewards/partnerships/" + partnershipId + "/check-ins").with(user(alice.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        // Alice checks in first
        mvc.perform(post("/api/rewards/partnerships/" + partnershipId + "/check-in")
                        .with(user(alice.getEmail())).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.viewerCheckedIn", is(true)))
                .andExpect(jsonPath("$.partnerCheckedIn", is(false)))
                .andExpect(jsonPath("$.requesterCheckedIn", is(true)))
                .andExpect(jsonPath("$.recipientCheckedIn", is(false)))
                .andExpect(jsonPath("$.bothCheckedIn", is(false)))
                .andExpect(jsonPath("$.currentStreak", is(0)))
                .andExpect(jsonPath("$.viewerCheckedInAt", notNullValue()));

        // Bob sees caller-relative flipped perspective
        mvc.perform(get("/api/rewards/partnerships/" + partnershipId + "/check-in").with(user(bob.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.viewerCheckedIn", is(false)))
                .andExpect(jsonPath("$.partnerCheckedIn", is(true)))
                .andExpect(jsonPath("$.partnerCheckedInAt", notNullValue()));

        // Alice duplicate submission blocked with 409
        mvc.perform(post("/api/rewards/partnerships/" + partnershipId + "/check-in")
                        .with(user(alice.getEmail())).with(csrf()))
                .andExpect(status().isConflict());
        assertEquals(1, checkIns.countByPartnershipId(partnershipId));

        // Bob checks in -> completes mutual streak
        mvc.perform(post("/api/rewards/partnerships/" + partnershipId + "/check-in")
                        .with(user(bob.getEmail())).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.viewerCheckedIn", is(true)))
                .andExpect(jsonPath("$.partnerCheckedIn", is(true)))
                .andExpect(jsonPath("$.bothCheckedIn", is(true)))
                .andExpect(jsonPath("$.currentStreak", is(1)))
                .andExpect(jsonPath("$.longestStreak", is(1)))
                .andExpect(jsonPath("$.lastCheckInDate", is(LocalDate.now().toString())));

        // Bob duplicate submission blocked with 409
        mvc.perform(post("/api/rewards/partnerships/" + partnershipId + "/check-in")
                        .with(user(bob.getEmail())).with(csrf()))
                .andExpect(status().isConflict());
        assertEquals(2, checkIns.countByPartnershipId(partnershipId));

        // History shows today as completed together for both partners
        mvc.perform(get("/api/rewards/partnerships/" + partnershipId + "/check-ins").with(user(bob.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].date", is(LocalDate.now().toString())))
                .andExpect(jsonPath("$[0].viewerCheckedIn", is(true)))
                .andExpect(jsonPath("$[0].partnerCheckedIn", is(true)))
                .andExpect(jsonPath("$[0].bothCheckedIn", is(true)));

        // Personal XP ledger is unaffected by shared check-ins
        assertEquals(0, xpTransactions.count());
    }

    @Test
    void streakContinuityResetAndLegacyCutoverGuard() throws Exception {
        Long p1 = createActivePartnership(alice, bob);
        AccountabilityPartnership partnership1 = partnerships.findById(p1).orElseThrow();
        LocalDate today = LocalDate.now();
        LocalDate yesterday = today.minusDays(1);

        PartnershipProgress prog1 = new PartnershipProgress();
        prog1.setPartnership(partnership1);
        prog1.setCurrentStreak(3);
        prog1.setLongestStreak(5);
        prog1.setLastCheckInDate(yesterday);
        prog1.setCheckInDate(yesterday);
        prog1.setRequesterCheckedIn(true);
        prog1.setRecipientCheckedIn(true);
        progressRepo.save(prog1);

        PartnershipCheckIn yAlice = new PartnershipCheckIn();
        yAlice.setPartnership(partnership1);
        yAlice.setUser(alice);
        yAlice.setCheckInDate(yesterday);
        yAlice.setCheckedInAt(LocalDateTime.now().minusDays(1));
        checkIns.save(yAlice);

        PartnershipCheckIn yBob = new PartnershipCheckIn();
        yBob.setPartnership(partnership1);
        yBob.setUser(bob);
        yBob.setCheckInDate(yesterday);
        yBob.setCheckedInAt(LocalDateTime.now().minusDays(1));
        checkIns.save(yBob);

        sharedCheckInService.checkIn(p1, alice.getEmail());
        var res1 = sharedCheckInService.checkIn(p1, bob.getEmail());
        assertEquals(4, res1.getCurrentStreak());
        assertEquals(5, res1.getLongestStreak());
        assertEquals(2, sharedCheckInService.getCheckInHistory(p1, alice.getEmail(), 30).size());

        // Broken streak resets to 0 on status and restarts at 1 after both check in
        User dave = makeUser("Dave", "dave@test.local");
        Long p2 = createActivePartnership(charlie, dave);
        AccountabilityPartnership partnership2 = partnerships.findById(p2).orElseThrow();
        PartnershipProgress prog2 = new PartnershipProgress();
        prog2.setPartnership(partnership2);
        prog2.setCurrentStreak(4);
        prog2.setLongestStreak(7);
        prog2.setLastCheckInDate(today.minusDays(3));
        prog2.setCheckInDate(today.minusDays(3));
        prog2.setRequesterCheckedIn(true);
        prog2.setRecipientCheckedIn(true);
        progressRepo.save(prog2);

        assertEquals(0, sharedCheckInService.getCheckInStatus(p2, charlie.getEmail()).getCurrentStreak());
        sharedCheckInService.checkIn(p2, charlie.getEmail());
        var res2 = sharedCheckInService.checkIn(p2, dave.getEmail());
        assertEquals(1, res2.getCurrentStreak());
        assertEquals(7, res2.getLongestStreak());

        // Legacy same-day snapshot (before partnership_check_ins existed) blocks duplicate check-in
        User eve = makeUser("Eve", "eve@test.local");
        User frank = makeUser("Frank", "frank@test.local");
        Long p3 = createActivePartnership(eve, frank);
        AccountabilityPartnership partnership3 = partnerships.findById(p3).orElseThrow();
        PartnershipProgress legacy = new PartnershipProgress();
        legacy.setPartnership(partnership3);
        legacy.setCurrentStreak(0);
        legacy.setLongestStreak(0);
        legacy.setCheckInDate(today);
        legacy.setRequesterCheckedIn(true);
        legacy.setRecipientCheckedIn(false);
        progressRepo.save(legacy);

        assertTrue(sharedCheckInService.getCheckInStatus(p3, eve.getEmail()).isViewerCheckedIn());
        ResponseStatusException dup = assertThrows(
                ResponseStatusException.class,
                () -> sharedCheckInService.checkIn(p3, eve.getEmail())
        );
        assertEquals(HttpStatus.CONFLICT, dup.getStatusCode());

        var completedLegacy = sharedCheckInService.checkIn(p3, frank.getEmail());
        assertTrue(completedLegacy.isBothCheckedIn());
        assertEquals(1, completedLegacy.getCurrentStreak());
    }

    @Test
    void concurrentDuplicateCheckInsAndConcurrentAcceptsStayConsistent() throws Exception {
        Long partnershipId = createActivePartnership(alice, bob);

        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            CountDownLatch ready = new CountDownLatch(2);
            CountDownLatch start = new CountDownLatch(1);

            List<Future<Boolean>> results = List.of(
                    pool.submit(() -> runCheckInRace(partnershipId, alice.getEmail(), ready, start)),
                    pool.submit(() -> runCheckInRace(partnershipId, alice.getEmail(), ready, start))
            );
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();

            int successes = 0;
            for (Future<Boolean> f : results) {
                if (f.get(10, TimeUnit.SECONDS)) successes++;
            }
            assertEquals(1, successes);
            assertEquals(1, checkIns.countByPartnershipId(partnershipId));
        }

        // Concurrent overlapping accepts must not deadlock and must leave exactly one ACCEPTED
        User dave = makeUser("Dave", "dave@test.local");
        User eve = makeUser("Eve", "eve@test.local");
        User frank = makeUser("Frank", "frank@test.local");
        accountabilityService.sendInvitation(dave.getEmail(), eve.getEmail());
        accountabilityService.sendInvitation(eve.getEmail(), frank.getEmail());

        Long inv1 = partnerships.findByRequesterIdAndStatus(dave.getId(), PartnershipStatus.PENDING).getFirst().getId();
        Long inv2 = partnerships.findByRequesterIdAndStatus(eve.getId(), PartnershipStatus.PENDING).getFirst().getId();

        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            CountDownLatch ready = new CountDownLatch(2);
            CountDownLatch start = new CountDownLatch(1);

            List<Future<Boolean>> results = List.of(
                    pool.submit(() -> runAcceptRace(eve.getEmail(), inv1, ready, start)),
                    pool.submit(() -> runAcceptRace(frank.getEmail(), inv2, ready, start))
            );
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();

            int accepted = 0;
            for (Future<Boolean> f : results) {
                if (f.get(10, TimeUnit.SECONDS)) accepted++;
            }
            assertEquals(1, accepted);

            PartnershipStatus s1 = partnerships.findById(inv1).orElseThrow().getStatus();
            PartnershipStatus s2 = partnerships.findById(inv2).orElseThrow().getStatus();
            assertTrue(
                    (s1 == PartnershipStatus.ACCEPTED && s2 == PartnershipStatus.REJECTED)
                            || (s1 == PartnershipStatus.REJECTED && s2 == PartnershipStatus.ACCEPTED)
            );
        }
    }

    private boolean runCheckInRace(Long partnershipId, String email, CountDownLatch ready, CountDownLatch start)
            throws InterruptedException {
        ready.countDown();
        start.await(5, TimeUnit.SECONDS);
        try {
            sharedCheckInService.checkIn(partnershipId, email);
            return true;
        } catch (ResponseStatusException ex) {
            assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
            return false;
        }
    }

    private boolean runAcceptRace(String email, Long invitationId, CountDownLatch ready, CountDownLatch start)
            throws InterruptedException {
        ready.countDown();
        start.await(5, TimeUnit.SECONDS);
        try {
            accountabilityService.respondToInvitation(email, invitationId, true);
            return true;
        } catch (ResponseStatusException ex) {
            assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
            return false;
        }
    }

    @Test
    void softTerminationPreservesHistoryAndAllowsRePartnership() throws Exception {
        Long p1 = createActivePartnership(alice, bob);
        sharedCheckInService.checkIn(p1, alice.getEmail());
        sharedCheckInService.checkIn(p1, bob.getEmail());

        // Recipient terminates partnership
        mvc.perform(delete("/api/rewards/partnerships/" + p1)
                        .with(user(bob.getEmail())).with(csrf()))
                .andExpect(status().isNoContent());

        // Records preserved
        AccountabilityPartnership ended = partnerships.findById(p1).orElseThrow();
        assertEquals(PartnershipStatus.ENDED, ended.getStatus());
        assertNotNull(ended.getEndedAt());
        assertEquals(bob.getId(), ended.getEndedBy().getId());
        assertTrue(progressRepo.findByPartnershipId(p1).isPresent());
        assertEquals(2, checkIns.countByPartnershipId(p1));

        // Active empty; past populated for both
        mvc.perform(get("/api/rewards/partnerships/active").with(user(alice.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mvc.perform(get("/api/rewards/partnerships/past").with(user(bob.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].partnershipId", is(p1.intValue())))
                .andExpect(jsonPath("$[0].status", is("ENDED")))
                .andExpect(jsonPath("$[0].endedByCurrentUser", is(true)))
                .andExpect(jsonPath("$[0].currentStreak", is(1)))
                .andExpect(jsonPath("$[0].longestStreak", is(1)));

        mvc.perform(get("/api/rewards/partnerships/past").with(user(alice.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].endedByCurrentUser", is(false)));

        // Preserved history remains readable for former partners
        mvc.perform(get("/api/rewards/partnerships/" + p1 + "/check-in").with(user(alice.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.partnershipStatus", is("ENDED")))
                .andExpect(jsonPath("$.currentStreak", is(1)));

        mvc.perform(get("/api/rewards/partnerships/" + p1 + "/check-ins").with(user(alice.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].bothCheckedIn", is(true)));

        // Mutating ended partnership returns 409
        mvc.perform(post("/api/rewards/partnerships/" + p1 + "/check-in")
                        .with(user(alice.getEmail())).with(csrf()))
                .andExpect(status().isConflict());
        mvc.perform(delete("/api/rewards/partnerships/" + p1)
                        .with(user(alice.getEmail())).with(csrf()))
                .andExpect(status().isConflict());

        // Starting a new partnership keeps previous history separate; requester can also terminate
        Long p2 = createActivePartnership(alice, bob);
        assertNotEquals(p1, p2);
        mvc.perform(delete("/api/rewards/partnerships/" + p2)
                        .with(user(alice.getEmail())).with(csrf()))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/rewards/partnerships/past").with(user(alice.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
        assertEquals(2, checkIns.countByPartnershipId(p1));
        assertEquals(0, checkIns.countByPartnershipId(p2));
    }

    @Test
    void unauthorizedAccessReturns403WithoutLeakingStatus() throws Exception {
        accountabilityService.sendInvitation(alice.getEmail(), bob.getEmail());
        Long inviteId = partnerships.findAll().getFirst().getId();

        // Requester cannot respond to own sent invitation
        mvc.perform(post("/api/rewards/partnerships/" + inviteId + "/respond")
                        .with(user(alice.getEmail())).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accept\":true}"))
                .andExpect(status().isForbidden());

        // Unrelated user cannot respond
        mvc.perform(post("/api/rewards/partnerships/" + inviteId + "/respond")
                        .with(user(charlie.getEmail())).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accept\":true}"))
                .andExpect(status().isForbidden());

        // Pending partnership check-in/history rejected for non-member with 403 (not 409)
        mvc.perform(get("/api/rewards/partnerships/" + inviteId + "/check-in").with(user(charlie.getEmail())))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/rewards/partnerships/" + inviteId + "/check-ins").with(user(charlie.getEmail())))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/rewards/partnerships/" + inviteId + "/check-in")
                        .with(user(charlie.getEmail())).with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/rewards/partnerships/" + inviteId)
                        .with(user(charlie.getEmail())).with(csrf()))
                .andExpect(status().isForbidden());

        // Nonexistent IDs return 404
        mvc.perform(get("/api/rewards/partnerships/999999/check-in").with(user(charlie.getEmail())))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/rewards/partnerships/999999/respond")
                        .with(user(bob.getEmail())).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accept\":true}"))
                .andExpect(status().isNotFound());

        // Accept and terminate: unrelated user still receives 403
        accountabilityService.respondToInvitation(bob.getEmail(), inviteId, true);
        mvc.perform(get("/api/rewards/partnerships/" + inviteId + "/check-in").with(user(charlie.getEmail())))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/rewards/partnerships/" + inviteId + "/check-ins").with(user(charlie.getEmail())))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/rewards/partnerships/" + inviteId + "/check-in")
                        .with(user(charlie.getEmail())).with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/rewards/partnerships/" + inviteId)
                        .with(user(charlie.getEmail())).with(csrf()))
                .andExpect(status().isForbidden());

        accountabilityService.endPartnership(inviteId, alice.getEmail());
        mvc.perform(get("/api/rewards/partnerships/" + inviteId + "/check-in").with(user(charlie.getEmail())))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/rewards/partnerships/" + inviteId + "/check-ins").with(user(charlie.getEmail())))
                .andExpect(status().isForbidden());
    }

    @Test
    void existingPersonalRewardsEndpointsRemainFunctional() throws Exception {
        mvc.perform(get("/api/rewards/me").with(user(alice.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalXp", is(0)))
                .andExpect(jsonPath("$.level", is(1)));

        mvc.perform(post("/api/rewards/check-in")
                        .with(user(alice.getEmail())).with(csrf()))
                .andExpect(status().isOk());

        mvc.perform(get("/api/rewards/me").with(user(alice.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalXp", is(5)))
                .andExpect(jsonPath("$.currentStreak", is(1)));

        mvc.perform(get("/api/rewards/badges").with(user(alice.getEmail())))
                .andExpect(status().isOk());

        mvc.perform(get("/api/rewards/history").with(user(alice.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].xpAmount", is(5)));
    }

    @Test
    void friendsLeaderboardConfirmQuestionAndMissedCheckInNotifications() throws Exception {
        // Friendship between Alice and Bob; Charlie is not a friend
        Friendship f = new Friendship();
        f.setLowUser(alice.getId() < bob.getId() ? alice : bob);
        f.setHighUser(alice.getId() < bob.getId() ? bob : alice);
        f.setRequester(alice);
        f.setAccepted(true);
        friendships.save(f);

        xpService.awardXp(bob.getEmail(), "GOAL_COMPLETED", "BOB_1", 120);
        xpService.awardXp(alice.getEmail(), "GOAL_COMPLETED", "ALICE_1", 50);
        xpService.awardXp(charlie.getEmail(), "GOAL_COMPLETED", "CHARLIE_1", 999);

        mvc.perform(get("/api/rewards/leaderboard").with(user(alice.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].name", is("Bob")))
                .andExpect(jsonPath("$[0].rank", is(1)))
                .andExpect(jsonPath("$[1].name", is("Alice")))
                .andExpect(jsonPath("$[1].currentUser", is(true)));

        // Active partnership accepted 2 days ago
        Long pid = createActivePartnership(alice, bob);
        AccountabilityPartnership p = partnerships.findById(pid).orElseThrow();
        p.setRespondedAt(LocalDateTime.now().minusDays(2));
        partnerships.save(p);

        // Alice checks in; Bob hasn't checked in yet
        sharedCheckInService.checkIn(pid, alice.getEmail());
        Long aliceCheckInId = checkIns.findByPartnershipIdAndCheckInDate(pid, LocalDate.now())
                .getFirst().getId();

        // Alice cannot review her own check-in
        mvc.perform(post("/api/rewards/partnerships/" + pid + "/check-ins/" + aliceCheckInId + "/review")
                        .with(user(alice.getEmail())).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"CONFIRM\"}"))
                .andExpect(status().isForbidden());

        // Bob questions Alice's check-in -> persisted and Alice receives a notification
        mvc.perform(post("/api/rewards/partnerships/" + pid + "/check-ins/" + aliceCheckInId + "/review")
                        .with(user(bob.getEmail())).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"QUESTION\",\"note\":\"Which goal did you finish?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.partnerVerificationStatus", is("QUESTIONED")))
                .andExpect(jsonPath("$.partnerVerificationNote", is("Which goal did you finish?")));

        assertEquals(1, notifications.countByUserIdAndReadFalse(alice.getId()));

        // Missed check-in alert notifies Alice (about Bob) once per day
        int alertsSent = missedCheckInService.notifyMissedForPartnership(pid, LocalDate.now());
        assertEquals(1, alertsSent);
        assertEquals(2, notifications.countByUserIdAndReadFalse(alice.getId()));
        assertEquals(0, notifications.countByUserIdAndReadFalse(bob.getId()));

        // Running again on the same day does not duplicate the alert
        assertEquals(0, missedCheckInService.notifyMissedForPartnership(pid, LocalDate.now()));
    }
}

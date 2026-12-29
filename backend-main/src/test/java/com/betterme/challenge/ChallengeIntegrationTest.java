package com.betterme.challenge;

import com.betterme.user.*;
import com.betterme.social.model.Friendship;
import com.betterme.social.repository.FriendshipRepository;
import com.betterme.rewards.repository.*;
import com.betterme.rewards.service.BadgeService;
import com.betterme.notification.service.NotificationEmailService;
import com.betterme.notification.repository.NotificationRepository;
import com.betterme.wisdom.DailyQuoteService;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.time.*;
import java.util.*;
import static com.betterme.challenge.ChallengeViews.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// Disposable test database; never reads the project's .env or contacts Supabase/Brevo.
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:challenges;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver", "spring.datasource.username=sa",
        "spring.datasource.password=", "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.config.import=", "betterme.challenges.reminder-cron=-",
        "app.remember-me-key=challenge-tests-only"
})
@AutoConfigureMockMvc
@Transactional
class ChallengeIntegrationTest {
    @Autowired ChallengeService service;
    @Autowired ChallengeRepository challenges;
    @Autowired ChallengeMemberRepository members;
    @Autowired ChallengeCheckInRepository checkIns;
    @Autowired ChallengePhotoRepository photos;
    @Autowired UserRepository users;
    @Autowired FriendshipRepository friends;
    @Autowired UserBadgeRepository awards;
    @Autowired BadgeService badges;
    @Autowired ChallengeMetricSource metrics;
    @Autowired NotificationRepository notifications;
    @Autowired MockMvc mvc;
    @MockitoBean NotificationEmailService email;
    @MockitoBean DailyQuoteService quotes;
    User a, b, outsider;

    @BeforeEach void setup() {
        a = makeUser("Alex", "alex"); b = makeUser("Jamie", "jamie"); outsider = makeUser("Outsider", "outsider");
        Friendship f = new Friendship(); f.setLowUser(a); f.setHighUser(b); f.setRequester(a); f.setAccepted(true); friends.save(f);
    }
    User makeUser(String name, String prefix) {
        User u = new User(); u.setFullName(name); u.setEmail(prefix + UUID.randomUUID() + "@challenge.test"); u.setPasswordHash("test-only"); return users.save(u);
    }
    Create input(int days, List<Long> ids) { return new Create("Read 20 pages", "Read 20 pages every day.", service.today(), days, "SUMMIT", "Reading Summit", ids); }
    Long create() { return service.create(a.getEmail(), input(7, List.of(b.getId()))).challenge().id(); }

    @Test void invitesOnlyAcceptedFriendsAndRecipientCanRespond() {
        assertThrows(ResponseStatusException.class, () -> service.create(a.getEmail(), input(7, List.of(outsider.getId()))));
        assertThrows(ResponseStatusException.class, () -> service.create(a.getEmail(), input(8, List.of())));
        Long id = create();
        assertEquals("INVITED", service.list(b.getEmail()).getFirst().membership());
        assertTrue(service.list(outsider.getEmail()).isEmpty());
        assertThrows(ResponseStatusException.class, () -> service.respond(outsider.getEmail(), id, true));
        assertThrows(ResponseStatusException.class, () -> service.checkIn(b.getEmail(), id, "", null));
        service.respond(b.getEmail(), id, true);
        assertEquals(2, service.detail(a.getEmail(), id).members().size());
        assertThrows(ResponseStatusException.class, () -> service.respond(b.getEmail(), id, true));
    }
    @Test void checkInAwardsTenPointsOnlyOnceAndLeaderboardSharesTies() {
        Long id = create(); service.respond(b.getEmail(), id, true);
        var first = service.checkIn(a.getEmail(), id, "Finished today's pages", null);
        assertEquals(0, first.challenge().points());
        Long firstEntry=first.checkIns().getFirst().id();
        assertThrows(ResponseStatusException.class, () -> service.approve(a.getEmail(),id,firstEntry));
        service.approve(b.getEmail(), id, firstEntry);
        first=service.detail(a.getEmail(),id);
        assertEquals(10, first.challenge().points());
        assertEquals(1, first.members().getFirst().rank());
        assertEquals(2, first.members().getLast().rank());
        assertThrows(ResponseStatusException.class, () -> service.checkIn(a.getEmail(), id, "Again", null));
        var pending = service.checkIn(b.getEmail(), id, "Finished my daily pages", null);
        var tied = service.approve(a.getEmail(), id, pending.checkIns().stream().filter(x->x.userId().equals(b.getId())).findFirst().orElseThrow().id());
        assertTrue(tied.members().stream().allMatch(m -> m.rank() == 1 && m.points() == 10));
        assertEquals(2, checkIns.findByMemberChallengeIdOrderByDateDescCreatedAtDesc(id).size());
        assertEquals(1.0, metrics.daily(a.getId(), service.today(), service.today()).get(service.today()));
        assertTrue(metrics.daily(outsider.getId(), service.today(), service.today()).isEmpty());
    }
    @Test void onlyChallengeMembersCanReadEvidenceAndFutureCheckInsAreRejected() {
        Long id = create(); var result = service.checkIn(a.getEmail(), id, "Photo proof", new byte[]{1,2,3});
        Long check = result.checkIns().getFirst().id();
        assertArrayEquals(new byte[]{1,2,3}, service.photo(a.getEmail(), id, check));
        assertThrows(ResponseStatusException.class, () -> service.photo(b.getEmail(), id, check));
        assertThrows(ResponseStatusException.class, () -> service.photo(outsider.getEmail(), id, check));
        service.respond(b.getEmail(), id, true);
        assertArrayEquals(new byte[]{1,2,3}, service.photo(b.getEmail(), id, check));
        GroupChallenge c = challenges.findById(id).orElseThrow(); c.startDate = service.today().plusDays(1); challenges.saveAndFlush(c);
        assertThrows(ResponseStatusException.class, () -> service.checkIn(b.getEmail(), id, "", null));
    }
    @Test void completionBadgeRequiresEveryDayAndIsGrantedOnce() {
        Long id = create(); service.respond(b.getEmail(),id,true); GroupChallenge c = challenges.findById(id).orElseThrow();
        c.startDate = service.today().minusDays(6); challenges.saveAndFlush(c);
        ChallengeMember member = members.findByChallengeIdAndUserId(id, a.getId()).orElseThrow();
        for (int day=0; day<6; day++) {
            ChallengeCheckIn log = new ChallengeCheckIn(); log.member=member; log.date=c.startDate.plusDays(day); log.note="Prepared test history";log.approvedAt=Instant.now();log.approvedBy=b;checkIns.save(log);
        }
        var submitted=service.checkIn(a.getEmail(), id, "Seventh day", null);
        assertFalse(awards.existsByUserIdAndBadgeId(a.getId(), c.badge.getId()));
        service.approve(b.getEmail(),id,submitted.checkIns().getFirst().id());
        assertTrue(awards.existsByUserIdAndBadgeId(a.getId(), c.badge.getId()));
        assertEquals(70, service.detail(a.getEmail(), id).challenge().points());
        service.daily(id); service.daily(id);
        assertEquals(1, awards.findByUserId(a.getId()).stream().filter(x -> x.getBadge().getId().equals(c.badge.getId())).count());
    }
    @Test void missedDaysNeverEarnCompletionBadgeAndLateInvitesCannotJoin() {
        Long id=create();GroupChallenge c=challenges.findById(id).orElseThrow();c.startDate=service.today().minusDays(6);challenges.saveAndFlush(c);
        service.checkIn(a.getEmail(), id, "Only one day", null);
        assertFalse(awards.existsByUserIdAndBadgeId(a.getId(), c.badge.getId()));
        assertThrows(ResponseStatusException.class, () -> service.respond(b.getEmail(), id, true));
        c.startDate=service.today().minusDays(7);challenges.saveAndFlush(c);
        assertThrows(ResponseStatusException.class, () -> service.checkIn(a.getEmail(), id, "Too late", null));
        service.daily(id);assertTrue(c.finished);
    }
    @Test void remindersAndOvertakeNotificationsAreDeduplicated() {
        Long id=create();service.respond(b.getEmail(),id,true);
        long initial=notifications.count();service.daily(id);long after=notifications.count();
        assertEquals(initial+2,after);service.daily(id);assertEquals(after,notifications.count());
        var submitted=service.checkIn(a.getEmail(),id,"Completed all my pages",null);
        service.approve(b.getEmail(),id,submitted.checkIns().getFirst().id());
        assertTrue(notifications.findByUserIdOrderByCreatedAtDesc(b.getId()).stream()
                .anyMatch(n -> n.getMessage().contains("moved ahead of you")));
    }
    @Test void catalogShowsLockedRequirementsWithoutLeakingOtherChallenges() {
        Long id=create();
        var catalog=badges.catalog(a.getEmail());
        assertTrue(catalog.stream().anyMatch(x -> x.name().equals("First Steps") && !x.earned() && x.target()==100 && x.unit().equals("XP")));
        assertTrue(catalog.stream().anyMatch(x -> x.name().equals("Reading Summit") && !x.earned() && x.target()==7));
        assertFalse(badges.catalog(outsider.getEmail()).stream().anyMatch(x -> x.name().equals("Reading Summit")));
    }
    @Test void apiRequiresCsrfValidatesInputsAndRendersExistingPages() throws Exception {
        mvc.perform(post("/challenges/api").with(user(a.getEmail())).contentType("application/json").content("{}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/challenges/api").with(user(a.getEmail())).with(csrf()).contentType("application/json").content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/goals").with(user(a.getEmail()))).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("challenges-tab")));
        mvc.perform(get("/profile").with(user(a.getEmail()))).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("First Steps")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Locked")));
    }
    @Test
    @org.springframework.transaction.annotation.Transactional(propagation = org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED)
    void concurrentDailyCheckInsCannotAwardDuplicatePoints() throws Exception {
        Long id = create();
        try (var pool = java.util.concurrent.Executors.newFixedThreadPool(2)) {
            var gate = new java.util.concurrent.CountDownLatch(1);
            java.util.concurrent.Callable<Boolean> call = () -> {
                gate.await();
                try { service.checkIn(a.getEmail(), id, "Concurrent check-in", null); return true; }
                catch (ResponseStatusException expected) { assertEquals(409, expected.getStatusCode().value()); return false; }
            };
            var first = pool.submit(call); var second = pool.submit(call); gate.countDown();
            assertNotEquals(first.get(10, java.util.concurrent.TimeUnit.SECONDS), second.get(10, java.util.concurrent.TimeUnit.SECONDS));
        }
        assertEquals(0, service.detail(a.getEmail(), id).challenge().points());
    }
    @Test
    @org.springframework.transaction.annotation.Transactional(propagation = org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED)
    void evidenceCanBeLoadedInALaterRequestWithoutExposingOtherChallenges() throws Exception {
        Long id=create();
        Long evidence=service.checkIn(a.getEmail(),id,"Evidence of completed pages",new byte[]{1,2,3}).checkIns().getFirst().id();
        mvc.perform(get("/challenges/api/"+id+"/check-ins/"+evidence+"/photo").with(user(a.getEmail())))
                .andExpect(status().isOk()).andExpect(content().bytes(new byte[]{1,2,3}));
        mvc.perform(get("/challenges/api/"+id+"/check-ins/"+evidence+"/photo").with(user(b.getEmail())))
                .andExpect(status().isNotFound());
        service.respond(b.getEmail(),id,true);
        mvc.perform(get("/challenges/api/"+id+"/check-ins/"+evidence+"/photo").with(user(b.getEmail())))
                .andExpect(status().isOk());
        assertThrows(ResponseStatusException.class,()->service.photo(a.getEmail(),id+999,evidence));
    }
    @Test void peerReviewCannotBeSelfGrantedOrRepeatedAndRequiresMembership() {
        Long id=create();service.respond(b.getEmail(),id,true);
        assertThrows(ResponseStatusException.class,()->service.checkIn(a.getEmail(),id,"",null));
        var submitted=service.checkIn(a.getEmail(),id,"Read pages 1 through 20",null);
        Long entry=submitted.checkIns().getFirst().id();
        assertEquals(0,submitted.challenge().points());
        assertTrue(submitted.checkIns().stream().noneMatch(CheckIn::canReview));
        assertThrows(ResponseStatusException.class,()->service.approve(a.getEmail(),id,entry));
        assertThrows(ResponseStatusException.class,()->service.approve(outsider.getEmail(),id,entry));
        service.approve(b.getEmail(),id,entry);
        assertThrows(ResponseStatusException.class,()->service.approve(b.getEmail(),id,entry));
        assertEquals(10,service.detail(a.getEmail(),id).challenge().points());
    }
    @Test void onlyCreatorCanDeleteChallengeAndAllCheckInsAndPhotosAreRemoved() {
        Long id=create();service.respond(b.getEmail(),id,true);
        var submitted=service.checkIn(a.getEmail(),id,"Finished pages with evidence",new byte[]{1,2,3});
        Long evidence=submitted.checkIns().getFirst().id();
        assertThrows(ResponseStatusException.class,()->service.delete(b.getEmail(),id));
        service.delete(a.getEmail(),id);
        assertFalse(challenges.existsById(id));
        assertTrue(members.findByChallengeIdOrderById(id).isEmpty());
        assertFalse(checkIns.existsById(evidence));assertFalse(photos.existsById(evidence));
        assertTrue(service.list(b.getEmail()).isEmpty());
    }
}

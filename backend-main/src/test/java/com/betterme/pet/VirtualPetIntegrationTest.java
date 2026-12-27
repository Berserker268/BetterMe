package com.betterme.pet;

import com.betterme.pet.model.PetStage;
import com.betterme.pet.model.VirtualPet;
import com.betterme.pet.repository.VirtualPetRepository;
import com.betterme.pet.service.VirtualPetService;
import com.betterme.rewards.model.UserProgress;
import com.betterme.rewards.repository.UserProgressRepository;
import com.betterme.rewards.repository.XpTransactionRepository;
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

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// Disposable in-memory H2 DB (PostgreSQL mode) — never touches Supabase.
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:virtualpet;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.config.import=",
        "app.remember-me-key=virtualpet-test-only-key"
})
@AutoConfigureMockMvc
class VirtualPetIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired VirtualPetRepository pets;
    @Autowired UserProgressRepository userProgress;
    @Autowired XpTransactionRepository xpTransactions;
    @Autowired VirtualPetService petService;
    @MockitoBean DailyQuoteService wisdom;

    User alice, bob;

    @BeforeEach
    void setup() {
        pets.deleteAll();
        xpTransactions.deleteAll();
        userProgress.deleteAll();
        users.deleteAll();

        alice = makeUser("Alice", "alice@pet.test");
        bob = makeUser("Bob", "bob@pet.test");
        when(wisdom.random()).thenReturn(new DailyQuoteService.Quote("Step by step.", "Test"));
    }

    private User makeUser(String name, String email) {
        User u = new User();
        u.setFullName(name);
        u.setEmail(email);
        u.setPasswordHash("test-only");
        return users.save(u);
    }

    private void setUserXp(User u, int xp) {
        UserProgress progress = userProgress.findByUserId(u.getId()).orElseGet(() -> {
            UserProgress p = new UserProgress();
            p.setUser(u);
            return p;
        });
        progress.setTotalXp(xp);
        progress.setLevel(1 + (int) Math.sqrt(xp / 100.0));
        userProgress.save(progress);
    }

    @Test
    void authRedirectsAndMutationsRequireCsrf() throws Exception {
        mvc.perform(get("/pet")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/api/pet")).andExpect(status().is3xxRedirection());

        mvc.perform(put("/api/pet/name")
                        .with(user(alice.getEmail()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Nova\"}"))
                .andExpect(status().isForbidden());

        mvc.perform(post("/api/pet/interact")
                        .with(user(alice.getEmail()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"PAT\"}"))
                .andExpect(status().isForbidden());

        mvc.perform(get("/pet").with(user(alice.getEmail())))
                .andExpect(status().isOk())
                .andExpect(view().name("pet"))
                .andExpect(content().string(containsString("petRenameForm")))
                .andExpect(content().string(containsString("petMilestones")))
                .andExpect(content().string(containsString("name=\"_csrf\"")));
    }

    @Test
    void creationPersistenceRenameValidationAndUserIsolation() throws Exception {
        mvc.perform(get("/api/pet").with(user(alice.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name", is("Ember")))
                .andExpect(jsonPath("$.stage", is("EGG")))
                .andExpect(jsonPath("$.mood", is("COZY")))
                .andExpect(jsonPath("$.totalInteractions", is(0)));

        // Validation rejects empty, overly long, or markup names
        mvc.perform(put("/api/pet/name")
                        .with(user(alice.getEmail())).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"   \"}"))
                .andExpect(status().isBadRequest());

        mvc.perform(put("/api/pet/name")
                        .with(user(alice.getEmail())).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"<script>alert(1)</script>\"}"))
                .andExpect(status().isBadRequest());

        mvc.perform(put("/api/pet/name")
                        .with(user(alice.getEmail())).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"1234567890123456789012345678901\"}"))
                .andExpect(status().isBadRequest());

        // Valid name trims whitespace and persists
        mvc.perform(put("/api/pet/name")
                        .with(user(alice.getEmail())).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"  Solstice  Fox  \"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name", is("Solstice Fox")));

        // Bob's pet is completely isolated from Alice's
        mvc.perform(get("/api/pet").with(user(bob.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name", is("Ember")))
                .andExpect(jsonPath("$.totalInteractions", is(0)));

        assertEquals(2, pets.count());
    }

    @Test
    void evolutionThresholdsFollowXpAndNeverRegress() throws Exception {
        setUserXp(alice, 0);
        assertEquals("EGG", petService.getPet(alice.getEmail()).stage());

        setUserXp(alice, 50);
        var hatch = petService.getPet(alice.getEmail());
        assertEquals("HATCHLING", hatch.stage());
        assertEquals(0, hatch.stageXpEarned());
        assertEquals(150, hatch.stageXpRequired());

        setUserXp(alice, 200);
        assertEquals("COMPANION", petService.getPet(alice.getEmail()).stage());

        setUserXp(alice, 500);
        assertEquals("GUARDIAN", petService.getPet(alice.getEmail()).stage());

        // Even if XP somehow dropped later, persisted highestStage never regresses
        setUserXp(alice, 100);
        assertEquals("GUARDIAN", petService.getPet(alice.getEmail()).stage());

        setUserXp(alice, 1200);
        var phoenix = petService.getPet(alice.getEmail());
        assertEquals("ASCENDANT", phoenix.stage());
        assertTrue(phoenix.maxStage());
        assertEquals(100, phoenix.stageProgressPercent());

        VirtualPet persisted = pets.findByUserId(alice.getId()).orElseThrow();
        assertEquals(PetStage.ASCENDANT, persisted.getHighestStage());

        // Missing 4 days lowers companion health and sets NEEDS_CARE, while stage remains ASCENDANT
        UserProgress progress = userProgress.findByUserId(alice.getId()).orElseThrow();
        progress.setLastCheckInDate(java.time.LocalDate.now().minusDays(4));
        userProgress.save(progress);
        var tired = petService.getPet(alice.getEmail());
        assertTrue(tired.health() < 65);
        assertEquals("NEEDS_CARE", tired.mood());
        assertEquals("ASCENDANT", tired.stage());

        // Profile page displays the user's companion and health
        mvc.perform(get("/profile").with(user(alice.getEmail())))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("profile-pet-card")))
                .andExpect(content().string(containsString("Dawn Phoenix")));
    }

    @Test
    void dailyInteractionIsIdempotentAwardsNoXpAndPreventsSpam() throws Exception {
        mvc.perform(post("/api/pet/interact")
                        .with(user(alice.getEmail())).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"INVALID\"}"))
                .andExpect(status().isBadRequest());

        mvc.perform(post("/api/pet/interact")
                        .with(user(alice.getEmail())).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"ENCOURAGE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.interactedToday", is(true)))
                .andExpect(jsonPath("$.totalInteractions", is(1)))
                .andExpect(jsonPath("$.lastInteractionType", is("ENCOURAGE")));

        // Second interaction on the same day blocked with 409
        mvc.perform(post("/api/pet/interact")
                        .with(user(alice.getEmail())).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"PAT\"}"))
                .andExpect(status().isConflict());

        // Zero XP farmed
        assertEquals(0, xpTransactions.count());
        assertEquals(1, pets.findByUserId(alice.getId()).orElseThrow().getTotalInteractions());

        // Concurrent duplicate interactions yield exactly one success
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            CountDownLatch ready = new CountDownLatch(2);
            CountDownLatch start = new CountDownLatch(1);
            List<Future<Boolean>> results = List.of(
                    pool.submit(() -> raceInteract(bob.getEmail(), ready, start)),
                    pool.submit(() -> raceInteract(bob.getEmail(), ready, start))
            );
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();
            int wins = 0;
            for (Future<Boolean> f : results) {
                if (f.get(10, TimeUnit.SECONDS)) wins++;
            }
            assertEquals(1, wins);
            assertEquals(1, pets.findByUserId(bob.getId()).orElseThrow().getTotalInteractions());
        }
    }

    private boolean raceInteract(String email, CountDownLatch ready, CountDownLatch start) throws InterruptedException {
        ready.countDown();
        start.await(5, TimeUnit.SECONDS);
        try {
            petService.interact(email, "PLAY");
            return true;
        } catch (ResponseStatusException ex) {
            assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
            return false;
        }
    }
}

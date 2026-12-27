package com.betterme.rewards;

import com.betterme.BackendMainApplication;
import com.betterme.goal.model.Goal;
import com.betterme.goal.model.GoalStatus;
import com.betterme.goal.repository.GoalRepository;
import com.betterme.journal.model.JournalEntry;
import com.betterme.journal.repository.JournalEntryRepository;
import com.betterme.social.service.SocialService;
import com.betterme.user.User;
import com.betterme.user.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDate;

/** Optional browser fixture on port 18082 using an isolated disposable H2 DB. */
public class CompletionBrowserFixture {

    public static void main(String[] args) {
        new SpringApplication(BackendMainApplication.class, Fixture.class).run(
                "--server.port=18082",
                "--spring.config.import=",
                "--spring.datasource.url=jdbc:h2:mem:completion-browser;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
                "--spring.datasource.driver-class-name=org.h2.Driver",
                "--spring.datasource.username=sa",
                "--spring.datasource.password=",
                "--spring.jpa.hibernate.ddl-auto=create-drop",
                "--app.remember-me-key=completion-browser-test-key",
                "--logging.level.org.hibernate.SQL=WARN",
                "--spring.jpa.show-sql=false"
        );
    }

    @TestConfiguration
    static class Fixture {
        @Bean
        CommandLineRunner seed(
                UserRepository users,
                PasswordEncoder passwords,
                SocialService social,
                GoalRepository goals,
                JournalEntryRepository journals) {

            return args -> {
                User alice = account(users, passwords, "Alice Rahman", "alice@browser.test");
                User bob = account(users, passwords, "Bob Karim", "bob@browser.test");

                // Make Alice & Bob friends so the Friends Leaderboard is populated.
                social.requestFriend(alice.getEmail(), bob.getId());
                social.respond(bob.getEmail(), social.requests(bob.getEmail(), 0).items().getFirst().id(), true);

                Goal g = new Goal();
                g.setUser(alice);
                g.setTitle("Finish sprint milestone");
                g.setProgress(60);
                g.setStatus(GoalStatus.IN_PROGRESS);
                g.setDeadline(LocalDate.now().plusDays(1));
                goals.save(g);

                JournalEntry entry = new JournalEntry();
                entry.setUser(alice);
                entry.setEntryDate(LocalDate.now());
                entry.setTitle("Private Browser Note");
                entry.setText("SECRET_BROWSER_JOURNAL_BODY_DO_NOT_LEAK");
                entry.setMood("Calm");
                entry.setPrivateNote(true);
                journals.save(entry);
            };
        }

        private User account(UserRepository users, PasswordEncoder passwords, String name, String email) {
            User u = new User();
            u.setFullName(name);
            u.setEmail(email);
            u.setPasswordHash(passwords.encode("BrowserTest123!"));
            return users.save(u);
        }
    }
}

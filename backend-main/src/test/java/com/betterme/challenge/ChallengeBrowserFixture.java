package com.betterme.challenge;

import com.betterme.BackendMainApplication;
import com.betterme.user.*;
import com.betterme.social.model.Friendship;
import com.betterme.social.repository.FriendshipRepository;
import org.springframework.boot.*;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Local browser checks only: dedicated accounts, disposable H2 and disabled email delivery. */
public class ChallengeBrowserFixture {
    public static void main(String[] args) {
        new SpringApplication(BackendMainApplication.class, Fixture.class).run(
                "--server.port=18083", "--spring.config.import=",
                "--spring.datasource.url=jdbc:h2:mem:challenge-browser;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
                "--spring.datasource.driver-class-name=org.h2.Driver", "--spring.datasource.username=sa",
                "--spring.datasource.password=", "--spring.jpa.hibernate.ddl-auto=create-drop",
                "--spring.mail.username=", "--app.mail.from=", "--betterme.challenges.reminder-cron=-",
                "--app.remember-me-key=challenge-browser-only", "--spring.devtools.restart.enabled=false");
    }
    @TestConfiguration
    static class Fixture {
        @Bean CommandLineRunner challengeDemo(UserRepository users, PasswordEncoder encoder, FriendshipRepository friends) {
            return args -> {
                User alex = account(users, encoder, "Alex Demo", "alex");
                User jamie = account(users, encoder, "Jamie Demo", "jamie");
                account(users, encoder, "Taylor Demo", "taylor");
                Friendship f = new Friendship(); f.setLowUser(alex); f.setHighUser(jamie); f.setRequester(alex); f.setAccepted(true); friends.save(f);
            };
        }
        private User account(UserRepository users, PasswordEncoder encoder, String name, String prefix) {
            User user = new User(); user.setFullName(name); user.setEmail(prefix + "@challenges.example");
            user.setPasswordHash(encoder.encode("ChallengeDemo123!")); return users.save(user);
        }
    }
}

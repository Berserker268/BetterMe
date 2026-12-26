package com.betterme.profile.service;

import com.betterme.goal.model.GoalStatus;
import com.betterme.goal.repository.GoalRepository;
import com.betterme.journal.repository.JournalEntryRepository;
import com.betterme.pet.dto.PetResponse;
import com.betterme.pet.service.VirtualPetService;
import com.betterme.prayer.repository.PrayerLogRepository;
import com.betterme.profile.model.UserProfile;
import com.betterme.profile.repository.UserProfileRepository;
import com.betterme.social.repository.FriendshipRepository;
import com.betterme.user.*;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import static com.betterme.profile.dto.ProfileViews.*;

@Service
@Transactional(readOnly = true)
public class ProfileService {
    private final UserRepository users;
    private final UserProfileRepository profiles;
    private final GoalRepository goals;
    private final JournalEntryRepository journals;
    private final PrayerLogRepository prayers;
    private final FriendshipRepository friends;
    private final VirtualPetService virtualPets;
    private final EntityManager entityManager;
    private final ZoneId zone;

    public ProfileService(UserRepository users, UserProfileRepository profiles, GoalRepository goals,
                          JournalEntryRepository journals, PrayerLogRepository prayers,
                          FriendshipRepository friends, VirtualPetService virtualPets, EntityManager entityManager,
                          @Value("${betterme.profile.zone:Asia/Dhaka}") String zone) {
        this.users = users; this.profiles = profiles; this.goals = goals; this.journals = journals;
        this.prayers = prayers; this.friends = friends; this.virtualPets = virtualPets; this.entityManager = entityManager;
        this.zone = ZoneId.of(zone);
    }

    public Shell shell() {
        return shell(SecurityContextHolder.getContext().getAuthentication().getName());
    }

    public Shell shell(String email) {
        User user = user(email);
        var profile = profiles.info(user.getId()).orElse(null);
        return new Shell(user.getFullName(), initials(user.getFullName()), photoUrl(profile == null ? null : profile.getPhotoUpdatedAt()));
    }

    public Page page(String email) {
        User user = user(email);
        Long id = user.getId();
        var profile = profiles.info(id).orElse(null);
        LocalDate today = LocalDate.now(zone), start = today.minusDays(29);
        Set<LocalDate> reflections = new HashSet<>(journals.activityDates(id, LocalDate.of(2000, 1, 1), today));
        Set<LocalDate> prayerDays = new HashSet<>(prayers.activityDates(id, LocalDate.of(2000, 1, 1), today));
        Set<LocalDate> activity = new HashSet<>(reflections); activity.addAll(prayerDays);
        int activeDays = (int) activity.stream().filter(date -> !date.isBefore(start)).count();
        int reflectionDays = (int) reflections.stream().filter(date -> !date.isBefore(start)).count();
        int loggedPrayerDays = (int) prayerDays.stream().filter(date -> !date.isBefore(start)).count();
        LocalDate cursor = activity.contains(today) ? today : today.minusDays(1);
        int streak = 0;
        while (activity.contains(cursor)) { streak++; cursor = cursor.minusDays(1); }
        String title = activeDays >= 20 ? "Habit builder" : activeDays >= 7 ? "Building momentum"
                : activeDays > 0 ? "Finding your rhythm" : "A new chapter";
        String summary = activeDays == 0 ? "Your story starts with one small step. Set a goal, write a reflection, or check in with prayer."
                : "You showed up on " + activeDays + " of the last 30 days. Every check-in adds to your story.";
        List<Day> week = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            LocalDate date = today.minusDays(i);
            week.add(new Day(date.format(DateTimeFormatter.ofPattern("EEEEE", Locale.ENGLISH)),
                    date.toString(), activity.contains(date), date.equals(today)));
        }
        var friendPage = friends.friends(id, PageRequest.of(0, 5));
        List<Friend> circle = friendPage.stream().map(f -> {
            User other = f.getLowUser().getId().equals(id) ? f.getHighUser() : f.getLowUser();
            return new Friend(other.getFullName(), initials(other.getFullName()), photoUrlFor(other.getId()));
        }).toList();
        List<Goal> recentGoals = goals.findByUserIdOrderByCreatedAtDesc(id, PageRequest.of(0, 4)).stream()
                .map(g -> new Goal(g.getId(), g.getTitle(), g.getProgress() == null ? 0 : g.getProgress(),
                        g.getStatus().name(), g.getDeadline())).toList();
        PetResponse petSnapshot = virtualPets.getPetSnapshot(email);
        PetCard petCard = new PetCard(
                petSnapshot.name(),
                petSnapshot.stage(),
                petSnapshot.stageTitle(),
                petSnapshot.health(),
                petSnapshot.moodLabel(),
                petSnapshot.stageProgressPercent()
        );
        return new Page(user.getFullName(), profile == null || profile.getBio() == null ? "" : profile.getBio(),
                initials(user.getFullName()), photoUrl(profile == null ? null : profile.getPhotoUpdatedAt()), goals.countByUserId(id),
                goals.countByUserIdAndStatus(id, GoalStatus.COMPLETED), journals.countByUserId(id),
                friendPage.getTotalElements(), streak, activeDays, (int) Math.round(activeDays * 100.0 / 30),
                reflectionDays, loggedPrayerDays, title, summary, recentGoals, circle, week, petCard);
    }

    @Transactional
    public Details update(String email, String name, String bio) {
        User user = lockedUser(email);
        String fullName = name == null ? "" : name.strip();
        String about = bio == null ? "" : bio.strip();
        if (fullName.length() < 2 || fullName.length() > 100) throw bad("Use 2–100 characters for your name.");
        if (about.length() > 160) throw bad("Keep your bio under 160 characters.");
        UserProfile profile = profiles.findById(user.getId()).orElseGet(() -> new UserProfile(user));
        user.setFullName(fullName); profile.setBio(about); profiles.save(profile);
        return new Details(fullName, about, initials(fullName));
    }

    @Transactional
    public String savePhoto(String email, byte[] photo) {
        User user = lockedUser(email);
        UserProfile profile = profiles.findById(user.getId()).orElseGet(() -> new UserProfile(user));
        profile.setPhoto(photo); profiles.save(profile);
        return photoUrl(profile.getPhotoUpdatedAt());
    }

    public byte[] photo(String email) {
        User user = user(email);
        return photoFor(user.getId());
    }

    public String photoUrlFor(Long userId) {
        return profiles.info(userId).map(info -> info.getPhotoUpdatedAt() == null ? null
                : "/profile/" + userId + "/photo?v=" + info.getPhotoUpdatedAt().toEpochMilli()).orElse(null);
    }

    public byte[] photoFor(Long userId) {
        UserProfile profile = profiles.findById(userId).orElseThrow(this::missing);
        if (profile.getPhoto() == null) throw missing();
        return profile.getPhoto();
    }

    private User lockedUser(String email) {
        User user = user(email);
        return entityManager.find(User.class, user.getId(), LockModeType.PESSIMISTIC_WRITE);
    }
    private User user(String email) { return users.findByEmail(email).orElseThrow(this::missing); }
    private String photoUrl(Instant updatedAt) {
        return updatedAt == null ? null : "/profile/photo?v=" + updatedAt.toEpochMilli();
    }
    private String initials(String name) {
        StringBuilder initials = new StringBuilder();
        Arrays.stream(name.strip().split("\\s+")).filter(part -> !part.isEmpty()).limit(2)
                .forEach(part -> initials.appendCodePoint(part.codePointAt(0)));
        return initials.toString().toUpperCase(Locale.ROOT);
    }
    private ResponseStatusException bad(String text) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, text); }
    private ResponseStatusException missing() { return new ResponseStatusException(HttpStatus.NOT_FOUND, "Profile unavailable."); }
}

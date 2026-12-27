package com.betterme.pet.service;

import com.betterme.fitness.repository.WorkoutRepository;
import com.betterme.goal.model.GoalStatus;
import com.betterme.goal.repository.GoalRepository;
import com.betterme.journal.repository.JournalEntryRepository;
import com.betterme.pet.dto.PetResponse;
import com.betterme.pet.dto.PetResponse.StageMilestone;
import com.betterme.pet.model.PetInteractionType;
import com.betterme.pet.model.PetStage;
import com.betterme.pet.model.VirtualPet;
import com.betterme.pet.repository.VirtualPetRepository;
import com.betterme.rewards.dto.UserProgressResponse;
import com.betterme.rewards.service.XpService;
import com.betterme.user.User;
import com.betterme.user.UserRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
public class VirtualPetService {

    private final VirtualPetRepository petRepository;
    private final UserRepository userRepository;
    private final XpService xpService;
    private final GoalRepository goalRepository;
    private final JournalEntryRepository journalRepository;
    private final WorkoutRepository workoutRepository;
    private final EntityManager entityManager;

    public VirtualPetService(
            VirtualPetRepository petRepository,
            UserRepository userRepository,
            XpService xpService,
            GoalRepository goalRepository,
            JournalEntryRepository journalRepository,
            WorkoutRepository workoutRepository,
            EntityManager entityManager) {

        this.petRepository = petRepository;
        this.userRepository = userRepository;
        this.xpService = xpService;
        this.goalRepository = goalRepository;
        this.journalRepository = journalRepository;
        this.workoutRepository = workoutRepository;
        this.entityManager = entityManager;
    }

    /**
     * Loads (or initializes) the authenticated user's persistent pet and promotes
     * highestStage monotonically when existing BetterMe XP crosses a threshold.
     */
    @Transactional
    public PetResponse getPet(String email) {
        User user = findUser(email);
        UserProgressResponse progress = xpService.getUserProgress(email);
        PetStage earnedStage = PetStage.forXp(safeInt(progress.getTotalXp()));

        VirtualPet pet = getOrCreatePet(user, false);
        PetStage effective = PetStage.max(pet.getHighestStage(), earnedStage);
        int computedHealth = computeHealth(user.getId(), progress, pet, LocalDate.now());
        boolean changed = false;
        if (pet.getHighestStage() != effective) {
            pet.setHighestStage(effective);
            changed = true;
        }
        if (pet.getHealth() == null || pet.getHealth() != computedHealth) {
            pet.setHealth(computedHealth);
            changed = true;
        }
        if (changed) {
            pet = petRepository.save(pet);
        }

        return toResponse(pet, user, progress, null);
    }

    /**
     * Read-only snapshot suitable for dashboard aggregation without creating/updating rows.
     */
    @Transactional(readOnly = true)
    public PetResponse getPetSnapshot(String email) {
        User user = findUser(email);
        UserProgressResponse progress = xpService.getUserProgress(email);
        VirtualPet pet = petRepository.findByUserId(user.getId()).orElse(null);
        return toResponse(pet, user, progress, null);
    }

    @Transactional
    public PetResponse renamePet(String email, String rawName) {
        User user = findUser(email);
        String cleaned = rawName == null ? "" : rawName.trim().replaceAll("\\s+", " ");
        if (cleaned.isEmpty() || cleaned.length() > 30) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Companion name must be between 1 and 30 characters."
            );
        }

        UserProgressResponse progress = xpService.getUserProgress(email);
        VirtualPet pet = getOrCreatePet(user, true);
        pet.setName(cleaned);
        pet.setHighestStage(PetStage.max(pet.getHighestStage(), PetStage.forXp(safeInt(progress.getTotalXp()))));
        pet = petRepository.save(pet);

        return toResponse(pet, user, progress, "Your companion is now named " + pet.getName() + ".");
    }

    /**
     * Allows one meaningful interaction per calendar day without awarding duplicate XP
     * or enabling request-spam farming.
     */
    @Transactional
    public PetResponse interact(String email, String rawType) {
        PetInteractionType type = parseInteractionType(rawType);
        User user = findUser(email);
        LocalDate today = LocalDate.now(); // Consistent with XpService, HomeService, and SharedCheckInService.

        VirtualPet pet = getOrCreatePet(user, true);
        if (today.equals(pet.getLastInteractedDate())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "You already spent time with " + pet.getName() + " today. Come back tomorrow!"
            );
        }

        UserProgressResponse progress = xpService.getUserProgress(email);
        PetStage effective = PetStage.max(pet.getHighestStage(), PetStage.forXp(safeInt(progress.getTotalXp())));
        pet.setHighestStage(effective);
        pet.setTotalInteractions(safeInt(pet.getTotalInteractions()) + 1);
        pet.setLastInteractedDate(today);
        pet.setLastInteractionType(type);
        pet.setLastInteractedAt(LocalDateTime.now());
        pet.setHealth(computeHealth(user.getId(), progress, pet, today));
        pet = petRepository.saveAndFlush(pet);

        String message = switch (type) {
            case PAT -> pet.getName() + " glows warmly and appreciates your care today.";
            case PLAY -> pet.getName() + " bounces happily beside you. Small joys keep momentum alive.";
            case ENCOURAGE -> pet.getName() + " perks up, ready to grow alongside your next step.";
        };

        return toResponse(pet, user, progress, message);
    }

    private VirtualPet getOrCreatePet(User user, boolean lockForUpdate) {
        Long userId = user.getId();
        VirtualPet existing = lockForUpdate
                ? petRepository.findByUserIdForUpdate(userId).orElse(null)
                : petRepository.findByUserId(userId).orElse(null);

        if (existing != null) {
            return existing;
        }

        // Lock the User row only during first-time initialization so concurrent requests
        // never trigger a duplicate-key exception inside the Hibernate session.
        entityManager.lock(user, LockModeType.PESSIMISTIC_WRITE);
        existing = lockForUpdate
                ? petRepository.findByUserIdForUpdate(userId).orElse(null)
                : petRepository.findByUserId(userId).orElse(null);
        if (existing != null) {
            return existing;
        }

        VirtualPet pet = new VirtualPet();
        pet.setUser(user);
        pet.setName(VirtualPet.DEFAULT_NAME);
        pet.setHighestStage(PetStage.EGG);
        pet.setTotalInteractions(0);
        return petRepository.saveAndFlush(pet);
    }

    private PetResponse toResponse(
            VirtualPet pet,
            User user,
            UserProgressResponse progress,
            String message) {

        int totalXp = safeInt(progress.getTotalXp());
        int level = progress.getLevel() == null ? 1 : progress.getLevel();
        int currentStreak = safeInt(progress.getCurrentStreak());
        int longestStreak = safeInt(progress.getLongestStreak());
        LocalDate today = LocalDate.now();

        PetStage storedStage = pet == null ? PetStage.EGG : pet.getHighestStage();
        PetStage stage = PetStage.max(storedStage, PetStage.forXp(totalXp));
        PetStage next = stage.next();

        int stageXpEarned;
        int stageXpRequired;
        int progressPercent;
        boolean maxStage = next == null;

        if (maxStage) {
            stageXpEarned = Math.max(0, totalXp - stage.getMinXp());
            stageXpRequired = 0;
            progressPercent = 100;
        } else {
            stageXpRequired = next.getMinXp() - stage.getMinXp();
            stageXpEarned = Math.max(0, Math.min(stageXpRequired, totalXp - stage.getMinXp()));
            progressPercent = (int) Math.min(100, Math.max(0, Math.round(stageXpEarned * 100.0 / stageXpRequired)));
        }

        Long userId = user.getId();
        boolean checkedInToday = today.equals(progress.getLastCheckInDate());
        boolean journaledToday = journalRepository.existsByUserIdAndEntryDate(userId, today);
        boolean workedOutToday = workoutRepository.existsByUserIdAndPerformedOn(userId, today);
        long completedGoals = goalRepository.countByUserIdAndStatus(userId, GoalStatus.COMPLETED);
        long journalEntries = journalRepository.countByUserId(userId);

        String name = pet == null ? VirtualPet.DEFAULT_NAME : pet.getName();
        int totalInteractions = pet == null ? 0 : safeInt(pet.getTotalInteractions());
        LocalDate lastInteractedDate = pet == null ? null : pet.getLastInteractedDate();
        boolean interactedToday = today.equals(lastInteractedDate);
        String lastInteractionType = pet == null || pet.getLastInteractionType() == null
                ? null
                : pet.getLastInteractionType().name();
        LocalDateTime lastInteractedAt = pet == null ? null : pet.getLastInteractedAt();
        int health = computeHealth(userId, progress, pet, today);

        // Health reflects consistency and declines on missed days without ever regressing evolution.
        String mood;
        String moodLabel;
        String moodMessage;
        if (health < 65) {
            mood = "NEEDS_CARE";
            moodLabel = "Needs care";
            moodMessage = name + " missed your company! Check in, journal, work out, or visit to boost health.";
        } else if (checkedInToday && (journaledToday || workedOutToday) && health >= 85) {
            mood = "THRIVING";
            moodLabel = "Thriving";
            moodMessage = name + " is in peak health and energized by your consistency today.";
        } else if (checkedInToday || journaledToday || workedOutToday || interactedToday || currentStreak >= 3) {
            mood = "HAPPY";
            moodLabel = "Healthy";
            moodMessage = name + " is feeling strong and happy to keep moving forward with you.";
        } else {
            mood = "COZY";
            moodLabel = "Resting";
            moodMessage = name + " is resting peacefully — check in today to keep health high.";
        }

        List<StageMilestone> milestones = new ArrayList<>();
        for (PetStage candidate : PetStage.ordered()) {
            milestones.add(new StageMilestone(
                    candidate.name(),
                    candidate.getOrder(),
                    candidate.getTitle(),
                    candidate.getTagline(),
                    candidate.getMinXp(),
                    candidate.getOrder() <= stage.getOrder(),
                    candidate == stage
            ));
        }

        return new PetResponse(
                pet == null ? null : pet.getId(),
                name,
                stage.name(),
                stage.getOrder(),
                stage.getTitle(),
                stage.getTagline(),
                next == null ? null : next.name(),
                next == null ? null : next.getTitle(),
                next == null ? null : next.getMinXp(),
                totalXp,
                level,
                stageXpEarned,
                stageXpRequired,
                progressPercent,
                maxStage,
                health,
                mood,
                moodLabel,
                moodMessage,
                currentStreak,
                longestStreak,
                completedGoals,
                journalEntries,
                totalInteractions,
                interactedToday,
                lastInteractedDate,
                lastInteractionType,
                lastInteractedAt,
                message,
                milestones
        );
    }

    private int computeHealth(Long userId, UserProgressResponse progress, VirtualPet pet, LocalDate today) {
        LocalDate lastCheckIn = progress.getLastCheckInDate();
        LocalDate lastInteract = pet == null ? null : pet.getLastInteractedDate();
        boolean activeToday = today.equals(lastCheckIn)
                || today.equals(lastInteract)
                || journalRepository.existsByUserIdAndEntryDate(userId, today)
                || workoutRepository.existsByUserIdAndPerformedOn(userId, today);

        LocalDate latestActivity = maxDate(lastCheckIn, lastInteract);
        if (activeToday) {
            latestActivity = today;
        }
        if (latestActivity == null) {
            // New user with no recorded activity yet starts healthy at 100, or gently dips if created days ago.
            if (pet != null && pet.getCreatedAt() != null) {
                long daysSinceJoin = Math.max(0, ChronoUnit.DAYS.between(pet.getCreatedAt().toLocalDate(), today));
                return (int) Math.max(15, 100 - daysSinceJoin * 15);
            }
            return 100;
        }

        long missedDays = Math.max(0, ChronoUnit.DAYS.between(latestActivity, today) - 1);
        int base = activeToday ? 100 : 90;
        return (int) Math.max(15, Math.min(100, base - missedDays * 15));
    }

    private LocalDate maxDate(LocalDate a, LocalDate b) {
        if (a == null) return b;
        if (b == null) return a;
        return a.isAfter(b) ? a : b;
    }

    private PetInteractionType parseInteractionType(String rawType) {
        if (rawType == null || rawType.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please choose an interaction.");
        }
        try {
            return PetInteractionType.valueOf(rawType.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Unsupported interaction. Choose PAT, PLAY, or ENCOURAGE."
            );
        }
    }

    private User findUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));
    }

    private int safeInt(Integer value) {
        return value == null ? 0 : value;
    }
}

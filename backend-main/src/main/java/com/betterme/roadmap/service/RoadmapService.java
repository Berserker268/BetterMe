package com.betterme.roadmap.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.betterme.goal.model.Goal;
import com.betterme.goal.repository.GoalRepository;
import com.betterme.roadmap.dto.RoadmapDetail;
import com.betterme.roadmap.dto.RoadmapForm;
import com.betterme.roadmap.dto.RoadmapStepForm;
import com.betterme.roadmap.dto.RoadmapSummary;
import com.betterme.roadmap.model.Roadmap;
import com.betterme.roadmap.model.RoadmapStep;
import com.betterme.roadmap.repository.RoadmapRepository;
import com.betterme.roadmap.repository.RoadmapStepRepository;
import com.betterme.user.User;
import com.betterme.user.UserRepository;

@Service
public class RoadmapService {

    private final RoadmapRepository roadmapRepository;
    private final RoadmapStepRepository stepRepository;
    private final GoalRepository goalRepository;
    private final UserRepository userRepository;

    public RoadmapService(RoadmapRepository roadmapRepository,
                          RoadmapStepRepository stepRepository,
                          GoalRepository goalRepository,
                          UserRepository userRepository) {
        this.roadmapRepository = roadmapRepository;
        this.stepRepository = stepRepository;
        this.goalRepository = goalRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<RoadmapSummary> getUserRoadmaps(String email) {
        User user = getUser(email);
        return roadmapRepository.findByUserIdOrderByCreatedAtDesc(user.getId())
                .stream()
                .map(this::toSummary)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Goal> getUserGoalsForLinking(String email) {
        User user = getUser(email);
        return goalRepository.findByUserId(user.getId());
    }

    @Transactional(readOnly = true)
    public RoadmapDetail getRoadmapDetail(Long roadmapId, String email) {
        User user = getUser(email);
        Roadmap roadmap = findOwnedRoadmap(roadmapId, user.getId());
        List<RoadmapStep> steps = stepRepository.findByRoadmapIdOrderByStepOrderAscIdAsc(roadmap.getId());
        int total = steps.size();
        int done = countDone(steps);
        String goalTitle = roadmap.getGoal() != null ? roadmap.getGoal().getTitle() : null;

        return new RoadmapDetail(
                roadmap.getId(),
                roadmap.getTitle(),
                goalTitle,
                total,
                done,
                calculatePercent(done, total),
                roadmap.getCreatedAt(),
                steps
        );
    }

    @Transactional
    public Long createRoadmap(RoadmapForm form, String email) {
        User user = getUser(email);
        Roadmap roadmap = new Roadmap();
        roadmap.setUser(user);
        roadmap.setTitle(form.getTitle().trim());

        if (form.getGoalId() != null) {
            Goal goal = goalRepository.findByIdAndUserId(form.getGoalId(), user.getId())
                    .orElseThrow(() -> new IllegalArgumentException("Selected goal was not found."));
            roadmap.setGoal(goal);
        }

        return roadmapRepository.save(roadmap).getId();
    }

    @Transactional
    public void deleteRoadmap(Long roadmapId, String email) {
        User user = getUser(email);
        Roadmap roadmap = findOwnedRoadmap(roadmapId, user.getId());
        roadmapRepository.delete(roadmap);
    }

    @Transactional
    public void addStep(Long roadmapId, RoadmapStepForm form, String email) {
        User user = getUser(email);
        Roadmap roadmap = findOwnedRoadmap(roadmapId, user.getId());
        List<RoadmapStep> existing = stepRepository.findByRoadmapIdOrderByStepOrderAscIdAsc(roadmap.getId());

        RoadmapStep step = new RoadmapStep();
        step.setRoadmap(roadmap);
        step.setTitle(form.getTitle().trim());
        step.setResourceUrl(cleanUrl(form.getResourceUrl()));
        step.setStepOrder(existing.size() + 1);
        step.setDone(false);

        stepRepository.save(step);
    }

    @Transactional
    public Long toggleStep(Long stepId, String email) {
        User user = getUser(email);
        RoadmapStep step = findOwnedStep(stepId, user.getId());
        step.setDone(!step.isDone());
        stepRepository.save(step);
        return step.getRoadmap().getId();
    }

    @Transactional
    public Long editStep(Long stepId, RoadmapStepForm form, String email) {
        User user = getUser(email);
        RoadmapStep step = findOwnedStep(stepId, user.getId());
        step.setTitle(form.getTitle().trim());
        step.setResourceUrl(cleanUrl(form.getResourceUrl()));
        stepRepository.save(step);
        return step.getRoadmap().getId();
    }

    @Transactional
    public Long moveStep(Long stepId, String direction, String email) {
        User user = getUser(email);
        RoadmapStep target = findOwnedStep(stepId, user.getId());
        Long roadmapId = target.getRoadmap().getId();

        List<RoadmapStep> steps = stepRepository.findByRoadmapIdOrderByStepOrderAscIdAsc(roadmapId);
        int index = -1;
        for (int i = 0; i < steps.size(); i++) {
            if (steps.get(i).getId().equals(stepId)) {
                index = i;
                break;
            }
        }

        int swapWith = "up".equalsIgnoreCase(direction) ? index - 1
                : ("down".equalsIgnoreCase(direction) ? index + 1 : -1);

        if (index >= 0 && swapWith >= 0 && swapWith < steps.size()) {
            RoadmapStep other = steps.get(swapWith);
            steps.set(swapWith, target);
            steps.set(index, other);
            // Re-number sequentially so order values never drift or collide after deletes.
            for (int i = 0; i < steps.size(); i++) {
                steps.get(i).setStepOrder(i + 1);
            }
            stepRepository.saveAll(steps);
        }

        return roadmapId;
    }

    @Transactional
    public Long deleteStep(Long stepId, String email) {
        User user = getUser(email);
        RoadmapStep step = findOwnedStep(stepId, user.getId());
        Roadmap roadmap = step.getRoadmap();
        Long roadmapId = roadmap.getId();

        roadmap.getSteps().remove(step);
        stepRepository.delete(step);

        List<RoadmapStep> remaining = stepRepository.findByRoadmapIdOrderByStepOrderAscIdAsc(roadmapId);
        for (int i = 0; i < remaining.size(); i++) {
            remaining.get(i).setStepOrder(i + 1);
        }
        stepRepository.saveAll(remaining);

        return roadmapId;
    }

    @Transactional(readOnly = true)
    public Long findRoadmapIdForStep(Long stepId, String email) {
        User user = getUser(email);
        return findOwnedStep(stepId, user.getId()).getRoadmap().getId();
    }

    private RoadmapSummary toSummary(Roadmap roadmap) {
        List<RoadmapStep> steps = roadmap.getSteps();
        int total = steps.size();
        int done = countDone(steps);
        String goalTitle = roadmap.getGoal() != null ? roadmap.getGoal().getTitle() : null;

        return new RoadmapSummary(
                roadmap.getId(),
                roadmap.getTitle(),
                goalTitle,
                total,
                done,
                calculatePercent(done, total),
                roadmap.getCreatedAt()
        );
    }

    private int countDone(List<RoadmapStep> steps) {
        int count = 0;
        for (RoadmapStep step : steps) {
            if (step.isDone()) {
                count++;
            }
        }
        return count;
    }

    private int calculatePercent(int done, int total) {
        if (total == 0) {
            return 0;
        }
        return (int) Math.round((done * 100.0) / total);
    }

    // Only allow safe web links so javascript: URLs cannot be stored.
    private String cleanUrl(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) {
            return null;
        }
        String trimmed = rawUrl.trim();
        if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
            throw new IllegalArgumentException("Resource link must start with http:// or https://");
        }
        return trimmed;
    }

    private Roadmap findOwnedRoadmap(Long roadmapId, Long userId) {
        return roadmapRepository.findByIdAndUserId(roadmapId, userId)
                .orElseThrow(() -> new IllegalArgumentException("Roadmap not found."));
    }

    private RoadmapStep findOwnedStep(Long stepId, Long userId) {
        return stepRepository.findByIdAndRoadmapUserId(stepId, userId)
                .orElseThrow(() -> new IllegalArgumentException("Roadmap step not found."));
    }

    private User getUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("User not found."));
    }
}
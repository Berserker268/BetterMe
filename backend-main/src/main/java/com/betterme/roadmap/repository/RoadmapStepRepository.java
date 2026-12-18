package com.betterme.roadmap.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.betterme.roadmap.model.RoadmapStep;

public interface RoadmapStepRepository extends JpaRepository<RoadmapStep, Long> {

    List<RoadmapStep> findByRoadmapIdOrderByStepOrderAscIdAsc(Long roadmapId);

    Optional<RoadmapStep> findByIdAndRoadmapUserId(Long id, Long userId);
}
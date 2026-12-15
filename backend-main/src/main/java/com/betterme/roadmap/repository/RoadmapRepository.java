package com.betterme.roadmap.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.betterme.roadmap.model.Roadmap;

public interface RoadmapRepository extends JpaRepository<Roadmap, Long> {

    List<Roadmap> findByUserIdOrderByCreatedAtDesc(Long userId);

    Optional<Roadmap> findByIdAndUserId(Long id, Long userId);
}
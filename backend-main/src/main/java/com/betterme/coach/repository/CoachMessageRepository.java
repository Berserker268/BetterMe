package com.betterme.coach.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.betterme.coach.model.CoachMessage;
import com.betterme.coach.model.CoachPersona;

public interface CoachMessageRepository extends JpaRepository<CoachMessage, Long> {

    List<CoachMessage> findTop10ByUserIdAndPersonaOrderByCreatedAtDescIdDesc(Long userId, CoachPersona persona);

    List<CoachMessage> findTop50ByUserIdAndPersonaOrderByCreatedAtDescIdDesc(Long userId, CoachPersona persona);

    void deleteByUserIdAndPersona(Long userId, CoachPersona persona);
}
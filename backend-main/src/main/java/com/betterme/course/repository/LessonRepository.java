package com.betterme.course.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.betterme.course.model.Lesson;

public interface LessonRepository extends JpaRepository<Lesson, Long> {

    List<Lesson> findByModuleIdOrderByLessonOrderAscIdAsc(Long moduleId);

    Optional<Lesson> findByIdAndModuleCourseUserId(Long id, Long userId);
}
package com.betterme.course.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.betterme.course.model.CourseModule;

public interface CourseModuleRepository extends JpaRepository<CourseModule, Long> {

    List<CourseModule> findByCourseIdOrderByModuleOrderAscIdAsc(Long courseId);

    Optional<CourseModule> findByIdAndCourseUserId(Long id, Long userId);
}
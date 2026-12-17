package com.betterme.course.service;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.betterme.course.dto.CourseDetail;
import com.betterme.course.dto.CourseForm;
import com.betterme.course.dto.CourseModuleForm;
import com.betterme.course.dto.CourseModuleView;
import com.betterme.course.dto.CourseSummary;
import com.betterme.course.dto.LessonForm;
import com.betterme.course.model.Course;
import com.betterme.course.model.CourseModule;
import com.betterme.course.model.Lesson;
import com.betterme.course.repository.CourseModuleRepository;
import com.betterme.course.repository.CourseRepository;
import com.betterme.course.repository.LessonRepository;
import com.betterme.user.User;
import com.betterme.user.UserRepository;

@Service
public class CourseService {

    private final CourseRepository courseRepository;
    private final CourseModuleRepository moduleRepository;
    private final LessonRepository lessonRepository;
    private final UserRepository userRepository;

    public CourseService(CourseRepository courseRepository,
                         CourseModuleRepository moduleRepository,
                         LessonRepository lessonRepository,
                         UserRepository userRepository) {
        this.courseRepository = courseRepository;
        this.moduleRepository = moduleRepository;
        this.lessonRepository = lessonRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<CourseSummary> getUserCourses(String email) {
        User user = getUser(email);
        return courseRepository.findByUserIdOrderByCreatedAtDesc(user.getId())
                .stream()
                .map(this::toSummary)
                .toList();
    }

    @Transactional(readOnly = true)
    public CourseDetail getCourseDetail(Long courseId, String email) {
        User user = getUser(email);
        Course course = findOwnedCourse(courseId, user.getId());
        List<CourseModule> modules = moduleRepository.findByCourseIdOrderByModuleOrderAscIdAsc(course.getId());

        List<CourseModuleView> moduleViews = new ArrayList<>();
        int totalLessons = 0;
        int completedLessons = 0;

        for (CourseModule module : modules) {
            List<Lesson> lessons = lessonRepository.findByModuleIdOrderByLessonOrderAscIdAsc(module.getId());
            int moduleTotal = lessons.size();
            int moduleDone = countDone(lessons);

            totalLessons += moduleTotal;
            completedLessons += moduleDone;

            moduleViews.add(new CourseModuleView(
                    module.getId(),
                    module.getModuleOrder(),
                    module.getTitle(),
                    moduleTotal,
                    moduleDone,
                    calculatePercent(moduleDone, moduleTotal),
                    lessons
            ));
        }

        return new CourseDetail(
                course.getId(),
                course.getTitle(),
                course.getDescription(),
                totalLessons,
                completedLessons,
                calculatePercent(completedLessons, totalLessons),
                course.getCreatedAt(),
                moduleViews
        );
    }

    @Transactional
    public Long createCourse(CourseForm form, String email) {
        User user = getUser(email);
        Course course = new Course();
        course.setUser(user);
        course.setTitle(form.getTitle().trim());
        course.setDescription(form.getDescription() != null ? form.getDescription().trim() : null);

        return courseRepository.save(course).getId();
    }

    @Transactional
    public void deleteCourse(Long courseId, String email) {
        User user = getUser(email);
        Course course = findOwnedCourse(courseId, user.getId());
        courseRepository.delete(course);
    }

    @Transactional
    public void addModule(Long courseId, CourseModuleForm form, String email) {
        User user = getUser(email);
        Course course = findOwnedCourse(courseId, user.getId());
        List<CourseModule> existing = moduleRepository.findByCourseIdOrderByModuleOrderAscIdAsc(course.getId());

        CourseModule module = new CourseModule();
        module.setCourse(course);
        module.setTitle(form.getTitle().trim());
        module.setModuleOrder(existing.size() + 1);

        moduleRepository.save(module);
    }

    @Transactional
    public Long deleteModule(Long moduleId, String email) {
        User user = getUser(email);
        CourseModule module = findOwnedModule(moduleId, user.getId());
        Course course = module.getCourse();
        Long courseId = course.getId();

        course.getModules().remove(module);
        moduleRepository.delete(module);

        List<CourseModule> remaining = moduleRepository.findByCourseIdOrderByModuleOrderAscIdAsc(courseId);
        for (int i = 0; i < remaining.size(); i++) {
            remaining.get(i).setModuleOrder(i + 1);
        }
        moduleRepository.saveAll(remaining);

        return courseId;
    }

    @Transactional
    public Long addLesson(Long moduleId, LessonForm form, String email) {
        User user = getUser(email);
        CourseModule module = findOwnedModule(moduleId, user.getId());
        List<Lesson> existing = lessonRepository.findByModuleIdOrderByLessonOrderAscIdAsc(module.getId());

        Lesson lesson = new Lesson();
        lesson.setModule(module);
        lesson.setTitle(form.getTitle().trim());
        lesson.setContentUrl(cleanUrl(form.getContentUrl()));
        lesson.setLessonOrder(existing.size() + 1);
        lesson.setDone(false);

        lessonRepository.save(lesson);
        return module.getCourse().getId();
    }

    @Transactional
    public Long toggleLesson(Long lessonId, String email) {
        User user = getUser(email);
        Lesson lesson = findOwnedLesson(lessonId, user.getId());
        lesson.setDone(!lesson.isDone());
        lessonRepository.save(lesson);
        return lesson.getModule().getCourse().getId();
    }

    @Transactional
    public Long deleteLesson(Long lessonId, String email) {
        User user = getUser(email);
        Lesson lesson = findOwnedLesson(lessonId, user.getId());
        CourseModule module = lesson.getModule();
        Long courseId = module.getCourse().getId();

        module.getLessons().remove(lesson);
        lessonRepository.delete(lesson);

        List<Lesson> remaining = lessonRepository.findByModuleIdOrderByLessonOrderAscIdAsc(module.getId());
        for (int i = 0; i < remaining.size(); i++) {
            remaining.get(i).setLessonOrder(i + 1);
        }
        lessonRepository.saveAll(remaining);

        return courseId;
    }

    @Transactional(readOnly = true)
    public Long findCourseIdForModule(Long moduleId, String email) {
        User user = getUser(email);
        return findOwnedModule(moduleId, user.getId()).getCourse().getId();
    }

    private CourseSummary toSummary(Course course) {
        List<CourseModule> modules = course.getModules();
        int totalLessons = 0;
        int completedLessons = 0;

        for (CourseModule module : modules) {
            List<Lesson> lessons = module.getLessons();
            totalLessons += lessons.size();
            completedLessons += countDone(lessons);
        }

        return new CourseSummary(
                course.getId(),
                course.getTitle(),
                course.getDescription(),
                modules.size(),
                totalLessons,
                completedLessons,
                calculatePercent(completedLessons, totalLessons),
                course.getCreatedAt()
        );
    }

    private int countDone(List<Lesson> lessons) {
        int count = 0;
        for (Lesson lesson : lessons) {
            if (lesson.isDone()) {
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
            throw new IllegalArgumentException("Content link must start with http:// or https://");
        }
        return trimmed;
    }

    private Course findOwnedCourse(Long courseId, Long userId) {
        return courseRepository.findByIdAndUserId(courseId, userId)
                .orElseThrow(() -> new IllegalArgumentException("Course not found."));
    }

    private CourseModule findOwnedModule(Long moduleId, Long userId) {
        return moduleRepository.findByIdAndCourseUserId(moduleId, userId)
                .orElseThrow(() -> new IllegalArgumentException("Module not found."));
    }

    private Lesson findOwnedLesson(Long lessonId, Long userId) {
        return lessonRepository.findByIdAndModuleCourseUserId(lessonId, userId)
                .orElseThrow(() -> new IllegalArgumentException("Lesson not found."));
    }

    private User getUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("User not found."));
    }
}
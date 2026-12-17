package com.betterme.course.controller;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.betterme.course.dto.CourseForm;
import com.betterme.course.dto.CourseModuleForm;
import com.betterme.course.dto.LessonForm;
import com.betterme.course.service.CourseService;

import jakarta.validation.Valid;

@Controller
@RequestMapping("/courses")
public class CourseController {

    private final CourseService courseService;

    public CourseController(CourseService courseService) {
        this.courseService = courseService;
    }

    @GetMapping
    public String listCourses(Authentication authentication, Model model) {
        model.addAttribute("courses", courseService.getUserCourses(authentication.getName()));
        if (!model.containsAttribute("courseForm")) {
            model.addAttribute("courseForm", new CourseForm());
        }
        return "courses";
    }

    @PostMapping("/create")
    public String createCourse(@Valid @ModelAttribute("courseForm") CourseForm form,
                               BindingResult result,
                               Authentication authentication,
                               Model model) {
        if (result.hasErrors()) {
            model.addAttribute("courses", courseService.getUserCourses(authentication.getName()));
            return "courses";
        }
        Long id = courseService.createCourse(form, authentication.getName());
        return "redirect:/courses/" + id;
    }

    @GetMapping("/{id}")
    public String viewCourse(@PathVariable Long id,
                             Authentication authentication,
                             Model model,
                             RedirectAttributes redirectAttributes) {
        try {
            model.addAttribute("course", courseService.getCourseDetail(id, authentication.getName()));
            if (!model.containsAttribute("moduleForm")) {
                model.addAttribute("moduleForm", new CourseModuleForm());
            }
            return "course-detail";
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/courses";
        }
    }

    @PostMapping("/{id}/modules/add")
    public String addModule(@PathVariable Long id,
                            @Valid @ModelAttribute("moduleForm") CourseModuleForm form,
                            BindingResult result,
                            Authentication authentication,
                            Model model,
                            RedirectAttributes redirectAttributes) {
        String email = authentication.getName();
        if (result.hasErrors()) {
            try {
                model.addAttribute("course", courseService.getCourseDetail(id, email));
                return "course-detail";
            } catch (IllegalArgumentException ex) {
                redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
                return "redirect:/courses";
            }
        }

        try {
            courseService.addModule(id, form, email);
            return "redirect:/courses/" + id;
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/courses";
        }
    }

    @PostMapping("/modules/{moduleId}/delete")
    public String deleteModule(@PathVariable Long moduleId,
                               Authentication authentication,
                               RedirectAttributes redirectAttributes) {
        try {
            Long courseId = courseService.deleteModule(moduleId, authentication.getName());
            return "redirect:/courses/" + courseId;
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/courses";
        }
    }

    @PostMapping("/modules/{moduleId}/lessons/add")
    public String addLesson(@PathVariable Long moduleId,
                            @Valid @ModelAttribute LessonForm form,
                            BindingResult result,
                            Authentication authentication,
                            RedirectAttributes redirectAttributes) {
        String email = authentication.getName();
        if (result.hasErrors()) {
            String message = result.getAllErrors().get(0).getDefaultMessage();
            redirectAttributes.addFlashAttribute("errorMessage", message);
            try {
                Long courseId = courseService.findCourseIdForModule(moduleId, email);
                return "redirect:/courses/" + courseId;
            } catch (IllegalArgumentException ex) {
                return "redirect:/courses";
            }
        }

        try {
            Long courseId = courseService.addLesson(moduleId, form, email);
            return "redirect:/courses/" + courseId;
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            try {
                Long courseId = courseService.findCourseIdForModule(moduleId, email);
                return "redirect:/courses/" + courseId;
            } catch (IllegalArgumentException notFound) {
                return "redirect:/courses";
            }
        }
    }

    @PostMapping("/lessons/{lessonId}/toggle")
    public String toggleLesson(@PathVariable Long lessonId,
                               Authentication authentication,
                               RedirectAttributes redirectAttributes) {
        try {
            Long courseId = courseService.toggleLesson(lessonId, authentication.getName());
            return "redirect:/courses/" + courseId;
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/courses";
        }
    }

    @PostMapping("/lessons/{lessonId}/delete")
    public String deleteLesson(@PathVariable Long lessonId,
                               Authentication authentication,
                               RedirectAttributes redirectAttributes) {
        try {
            Long courseId = courseService.deleteLesson(lessonId, authentication.getName());
            return "redirect:/courses/" + courseId;
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/courses";
        }
    }

    @PostMapping("/{id}/delete")
    public String deleteCourse(@PathVariable Long id,
                               Authentication authentication,
                               RedirectAttributes redirectAttributes) {
        try {
            courseService.deleteCourse(id, authentication.getName());
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/courses";
    }
}
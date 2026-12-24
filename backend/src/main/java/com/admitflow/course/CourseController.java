package com.admitflow.course;

import com.admitflow.auth.AuthenticatedStaffResolver;
import com.admitflow.common.ApiResponse;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/courses")
public class CourseController {

    private final CourseRepository courseRepository;
    private final AuthenticatedStaffResolver staffResolver;

    public CourseController(
            CourseRepository courseRepository,
            AuthenticatedStaffResolver staffResolver) {

        this.courseRepository = courseRepository;
        this.staffResolver = staffResolver;
    }

    public record CourseResponse(
            Long id,
            String name,
            String code,
            boolean active
    ) {}

    @GetMapping
    public ApiResponse<List<CourseResponse>> getCourses(
            Authentication authentication) {

        var staff = staffResolver.resolve(authentication);

        List<CourseResponse> courses = courseRepository
                .findByInstitutionIdAndActiveTrue(staff.institutionId())
                .stream()
                .map(course -> new CourseResponse(
                        course.getId(),
                        course.getName(),
                        course.getCode(),
                        course.isActive()
                ))
                .toList();

        return ApiResponse.success(
                "Courses retrieved successfully",
                courses
        );
    }
}
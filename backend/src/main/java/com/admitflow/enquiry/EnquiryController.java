package com.admitflow.enquiry;

import com.admitflow.auth.AuthenticatedStaffResolver;
import com.admitflow.auth.StaffUser;
import com.admitflow.auth.StaffUserRepository;
import com.admitflow.common.ApiResponse;
import com.admitflow.course.Course;
import com.admitflow.course.CourseRepository;

import jakarta.validation.constraints.NotBlank;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/v1/enquiries")
public class EnquiryController {

    private final EnquiryRepository enquiryRepository;
    private final CourseRepository courseRepository;
    private final StaffUserRepository staffUserRepository;
    private final AuthenticatedStaffResolver staffResolver;

    public EnquiryController(
            EnquiryRepository enquiryRepository,
            CourseRepository courseRepository,
            StaffUserRepository staffUserRepository,
            AuthenticatedStaffResolver staffResolver) {

        this.enquiryRepository = enquiryRepository;
        this.courseRepository = courseRepository;
        this.staffUserRepository = staffUserRepository;
        this.staffResolver = staffResolver;
    }

    public record CreateEnquiryRequest(
            Long courseId,
            @NotBlank String studentName,
            @NotBlank String studentPhone,
            @NotBlank String parentPhone,
            String studentEmail,
            String source,
            String notes
    ) {}

    public record EnquiryResponse(
            Long id,
            Long courseId,
            String courseName,
            String studentName,
            String studentPhone,
            String parentPhone,
            String studentEmail,
            String source,
            String status,
            String notes
    ) {}

    public record EnquiryPageResponse(
            List<EnquiryResponse> items,
            int page,
            int size,
            long totalElements,
            int totalPages
    ) {}

    @PostMapping
    @Transactional
    public ApiResponse<EnquiryResponse> createEnquiry(
            @RequestBody CreateEnquiryRequest request,
            Authentication authentication) {

        if (request == null
                || request.courseId() == null
                || request.studentName() == null
                || request.studentName().isBlank()
                || request.studentPhone() == null
                || request.studentPhone().isBlank()
                || request.parentPhone() == null
                || request.parentPhone().isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Course, student name, student phone and parent phone are required"
            );
        }

        var context = staffResolver.resolve(authentication);

        Course course = courseRepository
                .findByIdAndInstitutionIdAndActiveTrue(
                        request.courseId(),
                        context.institutionId()
                )
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Course not found"
                ));

        StaffUser staff = staffUserRepository
                .findById(context.staffUserId())
                .filter(StaffUser::isActive)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Staff account is no longer active"
                ));

        Enquiry enquiry = new Enquiry();

        enquiry.setInstitution(staff.getInstitution());
        enquiry.setCourse(course);
        enquiry.setCreatedBy(staff);
        enquiry.setStudentName(request.studentName().trim());
        enquiry.setStudentPhone(request.studentPhone().trim());
        enquiry.setParentPhone(request.parentPhone().trim());
        enquiry.setStudentEmail(normalizeOptional(request.studentEmail()));
        enquiry.setSource(normalizeOptional(request.source()));
        enquiry.setNotes(normalizeOptional(request.notes()));
        enquiry.setStatus("NEW");

        Enquiry saved = enquiryRepository.save(enquiry);

        return ApiResponse.success(
                "Enquiry created successfully",
                toResponse(saved)
        );
    }

    @GetMapping
    @Transactional(readOnly = true)
    public ApiResponse<EnquiryPageResponse> getEnquiries(
            Authentication authentication,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Page must be non-negative and size must be between 1 and 100"
            );
        }

        var context = staffResolver.resolve(authentication);

        Page<Enquiry> results = enquiryRepository.findByInstitutionId(
                context.institutionId(),
                PageRequest.of(page, size)
        );

        List<EnquiryResponse> items = results.getContent()
                .stream()
                .map(this::toResponse)
                .toList();

        EnquiryPageResponse response = new EnquiryPageResponse(
                items,
                results.getNumber(),
                results.getSize(),
                results.getTotalElements(),
                results.getTotalPages()
        );

        return ApiResponse.success(
                "Enquiries retrieved successfully",
                response
        );
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public ApiResponse<EnquiryResponse> getEnquiry(
            @PathVariable Long id,
            Authentication authentication) {

        var context = staffResolver.resolve(authentication);

        Enquiry enquiry = enquiryRepository
                .findByIdAndInstitutionId(
                        id,
                        context.institutionId()
                )
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Enquiry not found"
                ));

        return ApiResponse.success(
                "Enquiry retrieved successfully",
                toResponse(enquiry)
        );
    }

    private EnquiryResponse toResponse(Enquiry enquiry) {

        return new EnquiryResponse(
                enquiry.getId(),
                enquiry.getCourse().getId(),
                enquiry.getCourse().getName(),
                enquiry.getStudentName(),
                enquiry.getStudentPhone(),
                enquiry.getParentPhone(),
                enquiry.getStudentEmail(),
                enquiry.getSource(),
                enquiry.getStatus(),
                enquiry.getNotes()
        );
    }

    private static String normalizeOptional(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
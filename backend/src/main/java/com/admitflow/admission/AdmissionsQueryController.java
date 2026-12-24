package com.admitflow.admission;

import com.admitflow.auth.AuthenticatedStaffResolver;
import com.admitflow.common.ApiResponse;

import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admissions")
public class AdmissionsQueryController {

    private final AdmissionRepository admissionRepository;
    private final AuthenticatedStaffResolver staffResolver;

    public AdmissionsQueryController(
            AdmissionRepository admissionRepository,
            AuthenticatedStaffResolver staffResolver) {

        this.admissionRepository = admissionRepository;
        this.staffResolver = staffResolver;
    }

    public record AdmissionResponse(
            Long id,
            Long enquiryId,
            Long courseId,
            String courseName,
            String studentName,
            String studentPhone,
            String academicSession,
            String admissionNumber,
            String status
    ) {}

    @GetMapping
    @Transactional(readOnly = true)
    public ApiResponse<List<AdmissionResponse>> getAdmissions(
            Authentication authentication) {

        var staff = staffResolver.resolve(authentication);

        List<AdmissionResponse> admissions =
                admissionRepository
                        .findByInstitutionIdOrderByCreatedAtDesc(
                                staff.institutionId()
                        )
                        .stream()
                        .map(admission -> new AdmissionResponse(
                                admission.getId(),
                                admission.getEnquiry().getId(),
                                admission.getCourse().getId(),
                                admission.getCourse().getName(),
                                admission.getStudentName(),
                                admission.getStudentPhone(),
                                admission.getAcademicSession(),
                                admission.getAdmissionNumber(),
                                admission.getStatus()
                        ))
                        .toList();

        return ApiResponse.success(
                "Admissions retrieved successfully",
                admissions
        );
    }
}
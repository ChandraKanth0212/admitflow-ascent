package com.admitflow.admission;

import com.admitflow.auth.AuthenticatedStaffResolver;
import com.admitflow.auth.StaffUser;
import com.admitflow.auth.StaffUserRepository;
import com.admitflow.common.ApiResponse;
import com.admitflow.enquiry.Enquiry;
import com.admitflow.enquiry.EnquiryRepository;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/enquiries/{enquiryId}/admission")
public class AdmissionController {

    private final AdmissionRepository admissionRepository;
    private final EnquiryRepository enquiryRepository;
    private final StaffUserRepository staffUserRepository;
    private final AuthenticatedStaffResolver staffResolver;

    public AdmissionController(
            AdmissionRepository admissionRepository,
            EnquiryRepository enquiryRepository,
            StaffUserRepository staffUserRepository,
            AuthenticatedStaffResolver staffResolver) {

        this.admissionRepository = admissionRepository;
        this.enquiryRepository = enquiryRepository;
        this.staffUserRepository = staffUserRepository;
        this.staffResolver = staffResolver;
    }

    public record CreateAdmissionRequest(
            String academicSession,
            String admissionNumber
    ) {}

    public record AdmissionResponse(
            Long id,
            Long enquiryId,
            Long courseId,
            String courseName,
            String studentName,
            String academicSession,
            String admissionNumber,
            String status
    ) {}

    @PostMapping
    @Transactional
    public ApiResponse<AdmissionResponse> convertEnquiry(
            @PathVariable Long enquiryId,
            @RequestBody CreateAdmissionRequest request,
            Authentication authentication) {

        if (request == null
                || request.academicSession() == null
                || request.academicSession().isBlank()
                || request.admissionNumber() == null
                || request.admissionNumber().isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Academic session and admission number are required"
            );
        }

        String academicSession = request.academicSession().trim();
        String admissionNumber = request.admissionNumber().trim();

        if (academicSession.length() > 20
                || admissionNumber.length() > 50) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Academic session or admission number is too long"
            );
        }

        var context = staffResolver.resolve(authentication);

        Enquiry enquiry = enquiryRepository
                .findByIdAndInstitutionId(
                        enquiryId,
                        context.institutionId()
                )
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Enquiry not found"
                ));

        if (admissionRepository.existsByEnquiry_Id(enquiryId)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This enquiry has already been converted"
            );
        }

        if (admissionRepository
                .findByInstitutionIdAndAdmissionNumber(
                        context.institutionId(),
                        admissionNumber
                ).isPresent()) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Admission number already exists"
            );
        }

        if (admissionRepository
                .existsByInstitutionIdAndAcademicSessionAndStudentPhone(
                        context.institutionId(),
                        academicSession,
                        enquiry.getStudentPhone()
                )) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A student with this phone number already has an admission in this academic session"
            );
        }

        StaffUser staff = staffUserRepository
                .findById(context.staffUserId())
                .filter(StaffUser::isActive)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Staff account is no longer active"
                ));

        Admission admission = new Admission();

        admission.setInstitution(enquiry.getInstitution());
        admission.setEnquiry(enquiry);
        admission.setCourse(enquiry.getCourse());
        admission.setStudentName(enquiry.getStudentName());
        admission.setStudentPhone(enquiry.getStudentPhone());
        admission.setAcademicSession(academicSession);
        admission.setAdmissionNumber(admissionNumber);
        admission.setCreatedBy(staff);
        admission.setStatus("ACTIVE");

        Admission saved;

        try {
            saved = admissionRepository.saveAndFlush(admission);
        } catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Admission conflicts with an existing record"
            );
        }

        enquiry.setStatus("CONVERTED");
        enquiryRepository.save(enquiry);

        AdmissionResponse response = new AdmissionResponse(
                saved.getId(),
                enquiry.getId(),
                saved.getCourse().getId(),
                saved.getCourse().getName(),
                saved.getStudentName(),
                saved.getAcademicSession(),
                saved.getAdmissionNumber(),
                saved.getStatus()
        );

        return ApiResponse.success(
                "Enquiry converted into admission successfully",
                response
        );
    }
}
package com.admitflow.admission;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AdmissionRepository extends JpaRepository<Admission, Long> {

    List<Admission> findByInstitutionId(Long institutionId);

    List<Admission> findByInstitutionIdOrderByCreatedAtDesc(
            Long institutionId
    );

    List<Admission> findByInstitutionIdAndAcademicSession(
            Long institutionId,
            String academicSession
    );

    Optional<Admission> findByInstitutionIdAndAdmissionNumber(
            Long institutionId,
            String admissionNumber
    );

    boolean existsByInstitutionIdAndAcademicSessionAndStudentPhone(
            Long institutionId,
            String academicSession,
            String studentPhone
    );

    boolean existsByEnquiry_Id(Long enquiryId);
}
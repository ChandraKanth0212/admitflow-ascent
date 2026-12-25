package com.admitflow.application;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ApplicationRepository
        extends JpaRepository<Application, Long> {

    boolean existsByInstitutionIdAndAcademicSessionAndNormalizedStudentPhone(
            Long institutionId,
            String academicSession,
            String normalizedStudentPhone
    );
}
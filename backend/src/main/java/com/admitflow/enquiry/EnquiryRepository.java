package com.admitflow.enquiry;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface EnquiryRepository extends JpaRepository<Enquiry, Long> {

    Page<Enquiry> findByInstitutionId(
            Long institutionId,
            Pageable pageable
    );

    List<Enquiry> findByInstitutionIdAndStatus(
            Long institutionId,
            String status
    );

    List<Enquiry> findByInstitutionIdAndCourseId(
            Long institutionId,
            Long courseId
    );

    Optional<Enquiry> findByIdAndInstitutionId(
            Long id,
            Long institutionId
    );
}
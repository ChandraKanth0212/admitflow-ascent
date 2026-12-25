package com.admitflow.course;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CourseRepository extends JpaRepository<Course, Long> {

    List<Course> findByInstitutionId(Long institutionId);

    List<Course> findByInstitutionIdAndActiveTrue(Long institutionId);

    Optional<Course> findByInstitutionIdAndCode(
            Long institutionId,
            String code
    );

    boolean existsByInstitutionIdAndCode(
            Long institutionId,
            String code
    );

    Optional<Course> findByIdAndActiveTrue(Long id);

    Optional<Course> findByIdAndInstitutionIdAndActiveTrue(
            Long id,
            Long institutionId
    );
}
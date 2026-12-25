package com.admitflow.auth;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface StaffUserRepository extends JpaRepository<StaffUser, Long> {

    @Query("""
            SELECT staff
            FROM StaffUser staff
            WHERE staff.institution.id = :institutionId
              AND LOWER(staff.email) = LOWER(:email)
            """)
    Optional<StaffUser> findByInstitutionIdAndEmail(
            @Param("institutionId") Long institutionId,
            @Param("email") String email
    );

    boolean existsByInstitutionIdAndEmail(
            Long institutionId,
            String email
    );
}
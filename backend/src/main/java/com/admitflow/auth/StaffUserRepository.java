package com.admitflow.auth;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface StaffUserRepository extends JpaRepository<StaffUser, Long> {

    Optional<StaffUser> findByInstitutionIdAndEmail(Long institutionId, String email);

    boolean existsByInstitutionIdAndEmail(Long institutionId, String email);
}
package com.admitflow.application;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;

public interface ApplicationDocumentRepository
        extends JpaRepository<ApplicationDocument, Long> {

    List<ApplicationDocument>
    findByApplicationIdAndInstitutionIdOrderByUploadedAtAsc(
            Long applicationId,
            Long institutionId
    );

    Optional<ApplicationDocument> findByIdAndApplicationIdAndInstitutionId(
            Long id,
            Long applicationId,
            Long institutionId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT document
            FROM ApplicationDocument document
            WHERE document.id = :documentId
              AND document.application.id = :applicationId
              AND document.institution.id = :institutionId
            """)
    Optional<ApplicationDocument> findForReview(
            @Param("documentId") Long documentId,
            @Param("applicationId") Long applicationId,
            @Param("institutionId") Long institutionId
    );
}
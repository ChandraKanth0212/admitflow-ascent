package com.admitflow.application;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DocumentReviewRepository
        extends JpaRepository<DocumentReview, Long> {

    List<DocumentReview> findByDocumentIdOrderByCreatedAtAsc(Long documentId);
}
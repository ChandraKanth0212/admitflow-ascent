package com.admitflow.application;

import com.admitflow.auth.StaffUser;
import com.admitflow.institution.Institution;
import jakarta.persistence.*;

import org.hibernate.annotations.CreationTimestamp;

import java.time.OffsetDateTime;

@Entity
@Table(name = "document_reviews")
public class DocumentReview {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "institution_id", nullable = false)
    private Institution institution;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "document_id", nullable = false)
    private ApplicationDocument document;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reviewer_staff_user_id", nullable = false)
    private StaffUser reviewer;

    @Column(nullable = false, length = 20)
    private String decision;

    @Column(length = 1000)
    private String reason;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected DocumentReview() {
    }

    public DocumentReview(
            Institution institution,
            ApplicationDocument document,
            StaffUser reviewer,
            String decision,
            String reason) {

        this.institution = institution;
        this.document = document;
        this.reviewer = reviewer;
        this.decision = decision;
        this.reason = reason;
    }

    public Long getId() { return id; }
    public Institution getInstitution() { return institution; }
    public ApplicationDocument getDocument() { return document; }
    public StaffUser getReviewer() { return reviewer; }
    public String getDecision() { return decision; }
    public String getReason() { return reason; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
}
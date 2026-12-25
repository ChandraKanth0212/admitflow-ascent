package com.admitflow.application;

import com.admitflow.auth.AuthenticatedStaffResolver;
import com.admitflow.auth.StaffUser;
import com.admitflow.auth.StaffUserRepository;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.OffsetDateTime;
import java.util.Locale;

@Service
public class DocumentReviewService {

    private final ApplicationDocumentRepository documentRepository;
    private final DocumentReviewRepository reviewRepository;
    private final StaffUserRepository staffUserRepository;
    private final AuthenticatedStaffResolver staffResolver;

    public DocumentReviewService(
            ApplicationDocumentRepository documentRepository,
            DocumentReviewRepository reviewRepository,
            StaffUserRepository staffUserRepository,
            AuthenticatedStaffResolver staffResolver) {

        this.documentRepository = documentRepository;
        this.reviewRepository = reviewRepository;
        this.staffUserRepository = staffUserRepository;
        this.staffResolver = staffResolver;
    }

    public record ReviewResult(
            Long documentId,
            String status,
            String decision,
            String reason,
            OffsetDateTime reviewedAt
    ) {}

    @Transactional
    public ReviewResult review(
            Long applicationId,
            Long documentId,
            String requestedDecision,
            String requestedReason,
            Authentication authentication) {

        if (authentication == null
                || !authentication.getAuthorities().stream()
                .anyMatch(authority ->
                        "ROLE_ADMISSIONS".equals(authority.getAuthority()))) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only ADMISSIONS staff can review documents"
            );
        }

        var staffContext = staffResolver.resolve(authentication);

        ApplicationDocument document = documentRepository
                .findForReview(
                        documentId,
                        applicationId,
                        staffContext.institutionId()
                )
                .orElseThrow(this::documentNotFound);

        if (!"PENDING".equals(document.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Only pending documents can be reviewed"
            );
        }

        if (requestedDecision == null || requestedDecision.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Decision must be VERIFIED or REJECTED"
            );
        }

        String decision = requestedDecision
                .trim()
                .toUpperCase(Locale.ROOT);

        if (!"VERIFIED".equals(decision)
                && !"REJECTED".equals(decision)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Decision must be VERIFIED or REJECTED"
            );
        }

        String reason = normalizeReason(requestedReason);

        if ("REJECTED".equals(decision)
                && (reason == null || reason.isBlank())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A rejection reason is required"
            );
        }

        if (reason != null && reason.length() > 1000) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Review reason must not exceed 1000 characters"
            );
        }

        StaffUser reviewer = staffUserRepository
                .findById(staffContext.staffUserId())
                .filter(StaffUser::isActive)
                .filter(staff ->
                        staff.getInstitution().getId()
                                .equals(staffContext.institutionId()))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Staff account is no longer active"
                ));

        // Persist an immutable audit record and update the document
        // inside the same transaction.
        DocumentReview review = new DocumentReview(
                document.getInstitution(),
                document,
                reviewer,
                decision,
                reason
        );

        DocumentReview savedReview =
                reviewRepository.saveAndFlush(review);

        document.setStatus(decision);
        document.setUpdatedAt(OffsetDateTime.now());
        documentRepository.saveAndFlush(document);

        return new ReviewResult(
                document.getId(),
                document.getStatus(),
                savedReview.getDecision(),
                savedReview.getReason(),
                savedReview.getCreatedAt()
        );
    }

    private String normalizeReason(String reason) {
        if (reason == null || reason.isBlank()) {
            return null;
        }
        return reason.trim();
    }

    private ResponseStatusException documentNotFound() {
        return new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Document not found"
        );
    }
}
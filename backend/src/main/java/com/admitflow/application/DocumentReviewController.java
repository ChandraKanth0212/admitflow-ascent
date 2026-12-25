package com.admitflow.application;

import com.admitflow.common.ApiResponse;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/applications/{applicationId}/documents")
public class DocumentReviewController {

    private final DocumentReviewService reviewService;

    public DocumentReviewController(DocumentReviewService reviewService) {
        this.reviewService = reviewService;
    }

    public record ReviewRequest(
            @NotBlank @Size(max = 20) String decision,
            @Size(max = 1000) String reason
    ) {}

    @PostMapping("/{documentId}/verify")
    public ApiResponse<DocumentReviewService.ReviewResult> reviewDocument(
            @PathVariable Long applicationId,
            @PathVariable Long documentId,
            @Valid @RequestBody ReviewRequest request,
            Authentication authentication) {

        DocumentReviewService.ReviewResult result =
                reviewService.review(
                        applicationId,
                        documentId,
                        request.decision(),
                        request.reason(),
                        authentication
                );

        return ApiResponse.success(
                "Document review completed successfully",
                result
        );
    }
}
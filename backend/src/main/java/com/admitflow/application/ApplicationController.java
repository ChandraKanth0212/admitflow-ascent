package com.admitflow.application;

import com.admitflow.common.ApiResponse;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/applications")
public class ApplicationController {

    private final ApplicationService applicationService;
    private final ApplicationDocumentService documentService;

    public ApplicationController(
            ApplicationService applicationService,
            ApplicationDocumentService documentService) {

        this.applicationService = applicationService;
        this.documentService = documentService;
    }

    public record CreateApplicationRequest(
            @NotNull @Positive Long courseId,
            @NotBlank @Size(max = 20) String academicSession,
            @NotBlank @Size(max = 150) String studentName,
            @NotBlank @Size(max = 30) String studentPhone,
            @Size(max = 30) String parentPhone,
            @Email @Size(max = 255) String studentEmail
    ) {}

    public record ApplicationSubmissionResponse(
            Long id,
            String status,
            String applicationToken
    ) {}

    @PostMapping
    public ResponseEntity<ApiResponse<ApplicationSubmissionResponse>> submit(
            @Valid @RequestBody CreateApplicationRequest request) {

        ApplicationService.SubmissionResult result =
                applicationService.submit(
                        new ApplicationService.SubmissionCommand(
                                request.courseId(),
                                request.academicSession(),
                                request.studentName(),
                                request.studentPhone(),
                                request.parentPhone(),
                                request.studentEmail()
                        )
                );

        ApplicationSubmissionResponse response =
                new ApplicationSubmissionResponse(
                        result.id(),
                        result.status(),
                        result.applicationToken()
                );

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(
                        "Application submitted successfully",
                        response
                ));
    }

    @GetMapping("/{id}")
    public ApiResponse<ApplicationService.StatusResult> getStatus(
            @PathVariable Long id,
            @RequestHeader(
                    value = "X-Application-Token",
                    required = false
            ) String applicationToken) {

        return ApiResponse.success(
                "Application status retrieved successfully",
                applicationService.getStatus(id, applicationToken)
        );
    }

    @PostMapping(
            value = "/{id}/documents",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public ResponseEntity<ApiResponse<ApplicationDocumentService.UploadResult>>
            uploadDocument(
                    @PathVariable Long id,
                    @RequestHeader(
                            value = "X-Application-Token",
                            required = false
                    ) String applicationToken,
                    @RequestParam("documentType") String documentType,
                    @RequestParam("file") MultipartFile file) {

        ApplicationDocumentService.UploadResult result =
                documentService.upload(
                        id,
                        applicationToken,
                        documentType,
                        file
                );

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(
                        "Document uploaded successfully",
                        result
                ));
    }
}
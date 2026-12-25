package com.admitflow.application;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

@Service
public class ApplicationDocumentService {

    private final ApplicationRepository applicationRepository;
    private final ApplicationDocumentRepository documentRepository;
    private final DocumentStorageService storageService;

    public ApplicationDocumentService(
            ApplicationRepository applicationRepository,
            ApplicationDocumentRepository documentRepository,
            DocumentStorageService storageService) {

        this.applicationRepository = applicationRepository;
        this.documentRepository = documentRepository;
        this.storageService = storageService;
    }

    public record UploadResult(
            Long id,
            String documentType,
            String originalFilename,
            String contentType,
            long fileSize,
            String status
    ) {}

    @Transactional
    public UploadResult upload(
            Long applicationId,
            String rawToken,
            String documentType,
            MultipartFile file) {

        Application application = applicationRepository
                .findById(applicationId)
                .orElseThrow(this::applicationNotFound);

        verifyToken(application, rawToken);

        if (documentType == null
                || documentType.isBlank()
                || documentType.trim().length() > 100) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Document type is required and must be at most 100 characters"
            );
        }

        // Store the file only after the applicant has been authenticated.
        DocumentStorageService.StoredFile stored =
                storageService.store(file);

        try {
            ApplicationDocument document = new ApplicationDocument(
                    application.getInstitution(),
                    application,
                    documentType.trim(),
                    stored.originalFilename(),
                    stored.storageKey(),
                    stored.contentType(),
                    stored.fileSize(),
                    stored.sha256()
            );

            ApplicationDocument saved =
                    documentRepository.saveAndFlush(document);

            return new UploadResult(
                    saved.getId(),
                    saved.getDocumentType(),
                    saved.getOriginalFilename(),
                    saved.getContentType(),
                    saved.getFileSize(),
                    saved.getStatus()
            );

        } catch (RuntimeException exception) {
            // Remove the filesystem copy if database persistence fails.
            storageService.delete(stored.storageKey());
            throw exception;
        }
    }

    private void verifyToken(Application application, String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw applicationNotFound();
        }

        String suppliedHash = sha256(rawToken);

        boolean matches = MessageDigest.isEqual(
                application.getAccessTokenHash()
                        .getBytes(StandardCharsets.US_ASCII),
                suppliedHash.getBytes(StandardCharsets.US_ASCII)
        );

        if (!matches) {
            throw applicationNotFound();
        }
    }

    private String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(
                    digest.digest(value.getBytes(StandardCharsets.UTF_8))
            );
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(
                    "SHA-256 is unavailable",
                    exception
            );
        }
    }

    private ResponseStatusException applicationNotFound() {
        return new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Application not found"
        );
    }
}
package com.admitflow.application;

import com.admitflow.course.Course;
import com.admitflow.course.CourseRepository;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.OffsetDateTime;
import java.util.Base64;
import java.util.HexFormat;

@Service
public class ApplicationService {

    private final ApplicationRepository applicationRepository;
    private final CourseRepository courseRepository;
    private final IndianPhoneNumberNormalizer phoneNormalizer;
    private final SecureRandom secureRandom = new SecureRandom();

    public ApplicationService(
            ApplicationRepository applicationRepository,
            CourseRepository courseRepository,
            IndianPhoneNumberNormalizer phoneNormalizer) {

        this.applicationRepository = applicationRepository;
        this.courseRepository = courseRepository;
        this.phoneNormalizer = phoneNormalizer;
    }

    public record SubmissionCommand(
            Long courseId,
            String academicSession,
            String studentName,
            String studentPhone,
            String parentPhone,
            String studentEmail
    ) {}

    public record SubmissionResult(
            Long id,
            String status,
            String applicationToken
    ) {}

    public record StatusResult(
            Long id,
            String studentName,
            String courseName,
            String academicSession,
            String status,
            OffsetDateTime submittedAt
    ) {}

    @Transactional
    public SubmissionResult submit(SubmissionCommand command) {

        Course course = courseRepository
                .findByIdAndActiveTrue(command.courseId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Course not found"
                ));

        String normalizedPhone =
                phoneNormalizer.normalize(command.studentPhone());

        String session = command.academicSession().trim();

        boolean duplicate = applicationRepository
                .existsByInstitutionIdAndAcademicSessionAndNormalizedStudentPhone(
                        course.getInstitution().getId(),
                        session,
                        normalizedPhone
                );

        if (duplicate) {
            throw duplicateApplication();
        }

        String rawToken = generateToken();
        String tokenHash = sha256(rawToken);

        Application application = new Application(
                course.getInstitution(),
                course,
                session,
                command.studentName().trim(),
                command.studentPhone(),
                normalizedPhone,
                normalizeOptional(command.parentPhone()),
                normalizeOptional(command.studentEmail()),
                tokenHash
        );

        try {
            Application saved =
                    applicationRepository.saveAndFlush(application);

            return new SubmissionResult(
                    saved.getId(),
                    saved.getApplicationStatus(),
                    rawToken
            );
        } catch (DataIntegrityViolationException exception) {
            // The database unique constraint also protects concurrent submissions.
            throw duplicateApplication();
        }
    }

    @Transactional(readOnly = true)
    public StatusResult getStatus(Long applicationId, String rawToken) {

        if (rawToken == null || rawToken.isBlank()) {
            throw applicationNotFound();
        }

        Application application = applicationRepository
                .findById(applicationId)
                .orElseThrow(this::applicationNotFound);

        String suppliedHash = sha256(rawToken);

        boolean tokenMatches = MessageDigest.isEqual(
                application.getAccessTokenHash()
                        .getBytes(StandardCharsets.US_ASCII),
                suppliedHash.getBytes(StandardCharsets.US_ASCII)
        );

        if (!tokenMatches) {
            throw applicationNotFound();
        }

        return new StatusResult(
                application.getId(),
                application.getStudentName(),
                application.getCourse().getName(),
                application.getAcademicSession(),
                application.getApplicationStatus(),
                application.getCreatedAt()
        );
    }

    private String generateToken() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);

        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(bytes);
    }

    private String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(
                    value.getBytes(StandardCharsets.UTF_8)
            );
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(
                    "SHA-256 is unavailable",
                    exception
            );
        }
    }

    private String normalizeOptional(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private ResponseStatusException duplicateApplication() {
        return new ResponseStatusException(
                HttpStatus.CONFLICT,
                "An application already exists for this student in this academic session"
        );
    }

    private ResponseStatusException applicationNotFound() {
        return new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Application not found"
        );
    }
}
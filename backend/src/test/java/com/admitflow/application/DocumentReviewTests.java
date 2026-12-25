package com.admitflow.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@ActiveProfiles("test")
@Transactional
class DocumentReviewTests {

    @Container
    static final PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:17-alpine")
                    .withDatabaseName("admitflow_document_review_test")
                    .withUsername("test_user")
                    .withPassword("test_password");

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private Long institutionA;
    private Long courseA;
    private Long admissionsStaffA;
    private Long applicationA;
    private Long documentA;

    private String institutionCodeA;
    private String admissionsEmailA;
    private String adminEmailA;

    @BeforeEach
    void setUp() {
        institutionCodeA = "REVIEW-" +
                UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        admissionsEmailA = "admissions-" + UUID.randomUUID()
                + "@example.test";

        adminEmailA = "admin-" + UUID.randomUUID()
                + "@example.test";

        institutionA = insertInstitution(
                "Review Test Institution A",
                institutionCodeA
        );

        courseA = insertCourse(
                institutionA,
                "Review Test Course",
                "COURSE-" + UUID.randomUUID().toString().substring(0, 8)
        );

        admissionsStaffA = insertStaff(
                institutionA,
                "Admissions Reviewer",
                admissionsEmailA,
                "ADMISSIONS"
        );

        insertStaff(
                institutionA,
                "Administrator",
                adminEmailA,
                "ADMIN"
        );

        applicationA = insertApplication(institutionA, courseA);
        documentA = insertDocument(institutionA, applicationA);
    }

    @Test
    void admissionsStaffCanVerifyPendingDocument() throws Exception {
        review(
                institutionCodeA,
                admissionsEmailA,
                "ADMISSIONS",
                applicationA,
                documentA,
                "VERIFIED",
                null
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.status").value("VERIFIED"))
        .andExpect(jsonPath("$.data.decision").value("VERIFIED"));

        assertEquals("VERIFIED", documentStatus(documentA));
        assertEquals(1, reviewCount(documentA));
    }

    @Test
    void admissionsStaffCanRejectDocumentWithReason() throws Exception {
        review(
                institutionCodeA,
                admissionsEmailA,
                "ADMISSIONS",
                applicationA,
                documentA,
                "REJECTED",
                "The uploaded identity document is not readable."
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.status").value("REJECTED"))
        .andExpect(jsonPath("$.data.reason")
                .value("The uploaded identity document is not readable."));

        assertEquals("REJECTED", documentStatus(documentA));
        assertEquals(1, reviewCount(documentA));

        String storedReason = jdbcTemplate.queryForObject(
                """
                SELECT reason FROM document_reviews
                WHERE document_id = ?
                """,
                String.class,
                documentA
        );

        assertEquals(
                "The uploaded identity document is not readable.",
                storedReason
        );
    }

    @Test
    void rejectionWithoutReasonIsRejected() throws Exception {
        review(
                institutionCodeA,
                admissionsEmailA,
                "ADMISSIONS",
                applicationA,
                documentA,
                "REJECTED",
                "   "
        )
        .andExpect(status().isBadRequest());

        assertEquals("PENDING", documentStatus(documentA));
        assertEquals(0, reviewCount(documentA));
    }

    @Test
    void adminWithoutAdmissionsRoleCannotReviewDocument()
            throws Exception {
        review(
                institutionCodeA,
                adminEmailA,
                "ADMIN",
                applicationA,
                documentA,
                "VERIFIED",
                null
        )
        .andExpect(status().isForbidden());

        assertEquals("PENDING", documentStatus(documentA));
        assertEquals(0, reviewCount(documentA));
    }

    @Test
    void staffCannotReviewAnotherInstitutionsDocument()
            throws Exception {

        Long institutionB = insertInstitution(
                "Review Test Institution B",
                "FOREIGN-" + UUID.randomUUID()
                        .toString().substring(0, 8).toUpperCase()
        );

        Long courseB = insertCourse(
                institutionB,
                "Foreign Course",
                "FOREIGN-COURSE-" +
                        UUID.randomUUID().toString().substring(0, 8)
        );

        Long applicationB = insertApplication(institutionB, courseB);
        Long documentB = insertDocument(institutionB, applicationB);

        review(
                institutionCodeA,
                admissionsEmailA,
                "ADMISSIONS",
                applicationB,
                documentB,
                "VERIFIED",
                null
        )
        .andExpect(status().isNotFound());

        assertEquals("PENDING", documentStatus(documentB));
        assertEquals(0, reviewCount(documentB));
    }

    @Test
    void reviewedDocumentCannotBeReviewedAgain() throws Exception {
        review(
                institutionCodeA,
                admissionsEmailA,
                "ADMISSIONS",
                applicationA,
                documentA,
                "VERIFIED",
                null
        )
        .andExpect(status().isOk());

        review(
                institutionCodeA,
                admissionsEmailA,
                "ADMISSIONS",
                applicationA,
                documentA,
                "REJECTED",
                "Second review attempt"
        )
        .andExpect(status().isConflict());

        assertEquals("VERIFIED", documentStatus(documentA));
        assertEquals(1, reviewCount(documentA));
    }

    @Test
    void unsupportedDecisionIsRejected() throws Exception {
        review(
                institutionCodeA,
                admissionsEmailA,
                "ADMISSIONS",
                applicationA,
                documentA,
                "APPROVED",
                null
        )
        .andExpect(status().isBadRequest());

        assertEquals("PENDING", documentStatus(documentA));
        assertEquals(0, reviewCount(documentA));
    }

    private org.springframework.test.web.servlet.ResultActions review(
            String institutionCode,
            String email,
            String role,
            Long applicationId,
            Long documentId,
            String decision,
            String reason) throws Exception {

        String body;

        if (reason == null) {
            body = """
                    {
                        "decision": "%s"
                    }
                    """.formatted(decision);
        } else {
            body = """
                    {
                        "decision": "%s",
                        "reason": "%s"
                    }
                    """.formatted(decision, reason);
        }

        return mockMvc.perform(
                post(
                        "/api/v1/applications/{applicationId}/documents/{documentId}/verify",
                        applicationId,
                        documentId
                )
                .with(user(institutionCode + "|" + email).roles(role))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)
        );
    }

    private Long insertInstitution(String name, String code) {
        return jdbcTemplate.queryForObject(
                """
                INSERT INTO institutions (name, code, active)
                VALUES (?, ?, TRUE)
                RETURNING id
                """,
                Long.class,
                name,
                code
        );
    }

    private Long insertCourse(
            Long institutionId,
            String name,
            String code) {

        return jdbcTemplate.queryForObject(
                """
                INSERT INTO courses
                (institution_id, name, code, active)
                VALUES (?, ?, ?, TRUE)
                RETURNING id
                """,
                Long.class,
                institutionId,
                name,
                code
        );
    }

    private Long insertStaff(
            Long institutionId,
            String name,
            String email,
            String role) {

        return jdbcTemplate.queryForObject(
                """
                INSERT INTO staff_users
                (institution_id, full_name, email,
                 password_hash, role, active)
                VALUES (?, ?, ?, 'test-password-hash', ?, TRUE)
                RETURNING id
                """,
                Long.class,
                institutionId,
                name,
                email,
                role
        );
    }

    private Long insertApplication(
            Long institutionId,
            Long courseId) {

        String phone = "9" + String.format(
                "%09d",
                Math.abs(UUID.randomUUID().hashCode() % 1_000_000_000)
        );

        String tokenHash = UUID.randomUUID().toString().replace("-", "")
                + UUID.randomUUID().toString().replace("-", "");

        return jdbcTemplate.queryForObject(
                """
                INSERT INTO applications
                (institution_id, course_id, academic_session,
                 student_name, student_phone, normalized_student_phone,
                 access_token_hash)
                VALUES (?, ?, '2026-27', 'Review Test Student',
                        ?, ?, ?)
                RETURNING id
                """,
                Long.class,
                institutionId,
                courseId,
                phone,
                phone,
                tokenHash
        );
    }

    private Long insertDocument(
            Long institutionId,
            Long applicationId) {

        return jdbcTemplate.queryForObject(
                """
                INSERT INTO application_documents
                (institution_id, application_id, document_type,
                 original_filename, storage_key, content_type,
                 file_size, sha256, status)
                VALUES (?, ?, 'IDENTITY_PROOF', 'identity.pdf', ?,
                        'application/pdf', 100, ?, 'PENDING')
                RETURNING id
                """,
                Long.class,
                institutionId,
                applicationId,
                UUID.randomUUID(),
                "a".repeat(64)
        );
    }

    private String documentStatus(Long documentId) {
        return jdbcTemplate.queryForObject(
                "SELECT status FROM application_documents WHERE id = ?",
                String.class,
                documentId
        );
    }

    private Integer reviewCount(Long documentId) {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM document_reviews WHERE document_id = ?",
                Integer.class,
                documentId
        );
    }
}
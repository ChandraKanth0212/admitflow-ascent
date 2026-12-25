package com.admitflow;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;

import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
@Testcontainers
@ActiveProfiles("test")
@Transactional
class V5SchemaTests {

    @Container
    static final PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:17-alpine")
                    .withDatabaseName("admitflow_v5_test")
                    .withUsername("test_user")
                    .withPassword("test_password");

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private Long institutionA;
    private Long courseA;
    private Long admissionsStaffA;

    @BeforeEach
    void setUp() {
        institutionA = insertInstitution("V5 Tenant A", "V5-TENANT-A");
        courseA = insertCourse(institutionA, "V5 Course A", "V5-COURSE-A");
        admissionsStaffA = insertAdmissionsStaff(institutionA);
    }

    @Test
    void admissionsRoleIsSeeded() {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM staff_roles WHERE code = 'ADMISSIONS'",
                Integer.class
        );

        assertEquals(1, count);
    }

    @Test
    void duplicateNormalizedPhoneInSameInstitutionAndSessionIsRejected() {
        insertApplication(
                institutionA, courseA, "2026-27",
                "+91 98765-43210", "9876543210"
        );

        assertThrows(DataIntegrityViolationException.class, () ->
                insertApplication(
                        institutionA, courseA, "2026-27",
                        "9876543210", "9876543210"
                )
        );
    }

    @Test
    void samePhoneCanBeUsedInDifferentAcademicSessions() {
        insertApplication(
                institutionA, courseA, "2026-27",
                "9876543210", "9876543210"
        );

        insertApplication(
                institutionA, courseA, "2027-28",
                "9876543210", "9876543210"
        );

        Integer count = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*) FROM applications
                WHERE institution_id = ?
                  AND normalized_student_phone = ?
                """,
                Integer.class,
                institutionA,
                "9876543210"
        );

        assertEquals(2, count);
    }

    @Test
    void applicationCannotReferenceAnotherInstitutionsCourse() {
        Long institutionB = insertInstitution(
                "V5 Tenant B", "V5-TENANT-B"
        );
        Long courseB = insertCourse(
                institutionB, "V5 Course B", "V5-COURSE-B"
        );

        assertThrows(DataIntegrityViolationException.class, () ->
                insertApplication(
                        institutionA, courseB, "2026-27",
                        "9000000001", "9000000001"
                )
        );
    }

    @Test
    void documentCannotReferenceAnotherInstitutionsApplication() {
        Long institutionB = insertInstitution(
                "V5 Tenant B", "V5-TENANT-B"
        );
        Long courseB = insertCourse(
                institutionB, "V5 Course B", "V5-COURSE-B"
        );

        Long applicationB = insertApplication(
                institutionB, courseB, "2026-27",
                "9000000002", "9000000002"
        );

        assertThrows(DataIntegrityViolationException.class, () ->
                insertDocument(institutionA, applicationB)
        );
    }

    @Test
    void rejectedDocumentReviewRequiresAReason() {
        Long applicationId = insertApplication(
                institutionA, courseA, "2026-27",
                "9000000003", "9000000003"
        );
        Long documentId = insertDocument(institutionA, applicationId);

        assertThrows(DataIntegrityViolationException.class, () ->
                insertReview(
                        institutionA, documentId,
                        admissionsStaffA, "REJECTED", null
                )
        );
    }

    @Test
    void documentReviewCannotBeUpdated() {
        Long applicationId = insertApplication(
                institutionA, courseA, "2026-27",
                "9000000004", "9000000004"
        );
        Long documentId = insertDocument(institutionA, applicationId);

        Long reviewId = insertReview(
                institutionA, documentId,
                admissionsStaffA, "VERIFIED", null
        );

        assertThrows(DataAccessException.class, () ->
                jdbcTemplate.update(
                        "UPDATE document_reviews SET reason = ? WHERE id = ?",
                        "Attempted modification",
                        reviewId
                )
        );
    }

    @Test
    void documentReviewCannotBeDeleted() {
        Long applicationId = insertApplication(
                institutionA, courseA, "2026-27",
                "9000000005", "9000000005"
        );
        Long documentId = insertDocument(institutionA, applicationId);

        Long reviewId = insertReview(
                institutionA, documentId,
                admissionsStaffA, "VERIFIED", null
        );

        assertThrows(DataAccessException.class, () ->
                jdbcTemplate.update(
                        "DELETE FROM document_reviews WHERE id = ?",
                        reviewId
                )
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

    private Long insertAdmissionsStaff(Long institutionId) {
        return jdbcTemplate.queryForObject(
                """
                INSERT INTO staff_users
                (institution_id, full_name, email,
                 password_hash, role, active)
                VALUES (?, 'V5 Admissions Staff', ?,
                        'test-hash', 'ADMISSIONS', TRUE)
                RETURNING id
                """,
                Long.class,
                institutionId,
                "v5-admissions-" + UUID.randomUUID() + "@example.test"
        );
    }

    private Long insertApplication(
            Long institutionId,
            Long courseId,
            String session,
            String originalPhone,
            String normalizedPhone) {

        String tokenHash = UUID.randomUUID().toString().replace("-", "")
                + UUID.randomUUID().toString().replace("-", "");

        return jdbcTemplate.queryForObject(
                """
                INSERT INTO applications
                (institution_id, course_id, academic_session,
                 student_name, student_phone, normalized_student_phone,
                 parent_phone, student_email, access_token_hash)
                VALUES (?, ?, ?, 'V5 Test Student', ?, ?,
                        '8888888888', 'v5-student@example.test', ?)
                RETURNING id
                """,
                Long.class,
                institutionId,
                courseId,
                session,
                originalPhone,
                normalizedPhone,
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
                VALUES (?, ?, 'ID_PROOF', 'id-proof.pdf', ?,
                        'application/pdf', 1024, ?, 'PENDING')
                RETURNING id
                """,
                Long.class,
                institutionId,
                applicationId,
                UUID.randomUUID(),
                "a".repeat(64)
        );
    }

    private Long insertReview(
            Long institutionId,
            Long documentId,
            Long reviewerId,
            String decision,
            String reason) {

        return jdbcTemplate.queryForObject(
                """
                INSERT INTO document_reviews
                (institution_id, document_id,
                 reviewer_staff_user_id, decision, reason)
                VALUES (?, ?, ?, ?, ?)
                RETURNING id
                """,
                Long.class,
                institutionId,
                documentId,
                reviewerId,
                decision,
                reason
        );
    }
}

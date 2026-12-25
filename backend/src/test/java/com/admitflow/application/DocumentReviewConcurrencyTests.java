package com.admitflow.application;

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
import org.springframework.test.web.servlet.ResultActions;

import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@ActiveProfiles("test")
class DocumentReviewConcurrencyTests {

    @Container
    static final PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:17-alpine")
                    .withDatabaseName("admitflow_review_concurrency_test")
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

    @Test
    void concurrentReviewsAllowExactlyOneDecision() throws Exception {

        String suffix = UUID.randomUUID().toString().substring(0, 8)
                .toUpperCase();

        String institutionCode = "LOCK-" + suffix;
        String emailOne = "reviewer-one-" + suffix + "@example.test";
        String emailTwo = "reviewer-two-" + suffix + "@example.test";

        Long institutionId = insertInstitution(institutionCode);

        insertStaff(institutionId, "Reviewer One", emailOne);
        insertStaff(institutionId, "Reviewer Two", emailTwo);

        Long courseId = insertCourse(institutionId);
        Long applicationId = insertApplication(institutionId, courseId);
        Long documentId = insertDocument(institutionId, applicationId);
        Integer institutionCount = jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM institutions WHERE id = ? AND code = ? AND active = TRUE",
        Integer.class,
        institutionId,
        institutionCode
);

Integer reviewerOneCount = jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM staff_users WHERE institution_id = ? AND email = ? AND role = 'ADMISSIONS' AND active = TRUE",
        Integer.class,
        institutionId,
        emailOne
);

Integer reviewerTwoCount = jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM staff_users WHERE institution_id = ? AND email = ? AND role = 'ADMISSIONS' AND active = TRUE",
        Integer.class,
        institutionId,
        emailTwo
);

System.out.println("DEBUG institution count: " + institutionCount);
System.out.println("DEBUG reviewer one count: " + reviewerOneCount);
System.out.println("DEBUG reviewer two count: " + reviewerTwoCount);
System.out.println("DEBUG institution code: " + institutionCode);

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {
            Future<Integer> verification = executor.submit(() ->
                    submitReview(
                            ready,
                            start,
                            institutionCode,
                            emailOne,
                            applicationId,
                            documentId,
                            """
                            {"decision":"VERIFIED"}
                            """
                    )
            );

            Future<Integer> rejection = executor.submit(() ->
                    submitReview(
                            ready,
                            start,
                            institutionCode,
                            emailTwo,
                            applicationId,
                            documentId,
                            """
                            {
                                "decision":"REJECTED",
                                "reason":"Concurrent rejection test"
                            }
                            """
                    )
            );

            assertTrue(
                    ready.await(10, TimeUnit.SECONDS),
                    "Both reviewers should be ready"
            );

            start.countDown();

            int verificationStatus = verification.get(20, TimeUnit.SECONDS);
            int rejectionStatus = rejection.get(20, TimeUnit.SECONDS);

            int successCount =
                    (verificationStatus == 200 ? 1 : 0)
                    + (rejectionStatus == 200 ? 1 : 0);

            int conflictCount =
                    (verificationStatus == 409 ? 1 : 0)
                    + (rejectionStatus == 409 ? 1 : 0);

            assertEquals(
                    1,
                    successCount,
                    "Exactly one review decision must succeed"
            );

            assertEquals(
                    1,
                    conflictCount,
                    "The competing decision must receive HTTP 409"
            );

            Integer reviewCount = jdbcTemplate.queryForObject(
                    """
                    SELECT COUNT(*)
                    FROM document_reviews
                    WHERE document_id = ?
                    """,
                    Integer.class,
                    documentId
            );

            assertEquals(
                    1,
                    reviewCount,
                    "Only one review history record must be created"
            );

            String documentStatus = jdbcTemplate.queryForObject(
                    """
                    SELECT status
                    FROM application_documents
                    WHERE id = ?
                    """,
                    String.class,
                    documentId
            );

            String reviewDecision = jdbcTemplate.queryForObject(
                    """
                    SELECT decision
                    FROM document_reviews
                    WHERE document_id = ?
                    """,
                    String.class,
                    documentId
            );

            assertEquals(
                    documentStatus,
                    reviewDecision,
                    "Document status and the recorded decision must agree"
            );

            assertTrue(
                    "VERIFIED".equals(documentStatus)
                    || "REJECTED".equals(documentStatus)
            );

        } finally {
            start.countDown();
            executor.shutdownNow();
        }
    }

    private Integer submitReview(
            CountDownLatch ready,
            CountDownLatch start,
            String institutionCode,
            String email,
            Long applicationId,
            Long documentId,
            String body) throws Exception {

        ready.countDown();

        if (!start.await(10, TimeUnit.SECONDS)) {
            throw new IllegalStateException(
                    "Review request did not receive the start signal"
            );
        }

        ResultActions result = mockMvc.perform(
                post(
                        "/api/v1/applications/{applicationId}/documents/{documentId}/verify",
                        applicationId,
                        documentId
                )
                .with(user(institutionCode + "|" + email)
                        .roles("ADMISSIONS"))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)
        );

        var response = result.andReturn().getResponse();

System.out.println(
        "REVIEW REQUEST: " + email
        + " | HTTP: " + response.getStatus()
        + " | BODY: " + response.getContentAsString()
);

return response.getStatus();
    }

    private Long insertInstitution(String code) {
        return jdbcTemplate.queryForObject(
                """
                INSERT INTO institutions (name, code, active)
                VALUES ('Review Concurrency Institution', ?, TRUE)
                RETURNING id
                """,
                Long.class,
                code
        );
    }

    private void insertStaff(
            Long institutionId,
            String name,
            String email) {

        jdbcTemplate.update(
                """
                INSERT INTO staff_users
                (institution_id, full_name, email,
                 password_hash, role, active)
                VALUES (?, ?, ?, 'test-hash', 'ADMISSIONS', TRUE)
                """,
                institutionId,
                name,
                email
        );
    }

    private Long insertCourse(Long institutionId) {
        return jdbcTemplate.queryForObject(
                """
                INSERT INTO courses
                (institution_id, name, code, active)
                VALUES (?, 'Concurrency Course', ?, TRUE)
                RETURNING id
                """,
                Long.class,
                institutionId,
                "LOCK-COURSE-" + UUID.randomUUID()
        );
    }

    private Long insertApplication(Long institutionId, Long courseId) {
        String hash = UUID.randomUUID().toString().replace("-", "")
                + UUID.randomUUID().toString().replace("-", "");

        return jdbcTemplate.queryForObject(
                """
                INSERT INTO applications
                (institution_id, course_id, academic_session,
                 student_name, student_phone, normalized_student_phone,
                 access_token_hash)
                VALUES (?, ?, '2026-27', 'Lock Test Student',
                        '9876543210', '9876543210', ?)
                RETURNING id
                """,
                Long.class,
                institutionId,
                courseId,
                hash
        );
    }

    private Long insertDocument(Long institutionId, Long applicationId) {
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
}

package com.admitflow;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Testcontainers
@ActiveProfiles("test")
class AdmissionConcurrencyTests {

    @Container
    static final PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:17-alpine")
                    .withDatabaseName("admitflow_concurrency_test")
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

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    void concurrentAdmissionsForSameStudentAllowOnlyOneInsert()
            throws Exception {

        // 1. Create isolated test institution.
        Long institutionId = jdbcTemplate.queryForObject(
                """
                INSERT INTO institutions (name, code, active)
                VALUES ('Concurrency Test Institution',
                        'CONCURRENT-TEST', TRUE)
                RETURNING id
                """,
                Long.class
        );

        // 2. Create test staff account.
        Long staffId = jdbcTemplate.queryForObject(
                """
                INSERT INTO staff_users
                (institution_id, full_name, email,
                 password_hash, role, active)
                VALUES (?, 'Concurrency Admin',
                        'concurrent@example.test',
                        'test-hash', 'ADMIN', TRUE)
                RETURNING id
                """,
                Long.class,
                institutionId
        );

        // 3. Create course.
        Long courseId = jdbcTemplate.queryForObject(
                """
                INSERT INTO courses
                (institution_id, name, code, active)
                VALUES (?, 'Concurrency Course',
                        'CONCURRENT-COURSE', TRUE)
                RETURNING id
                """,
                Long.class,
                institutionId
        );

        // 4. Create two separate enquiries for the same student phone.
        String studentPhone = "7777000000";

        Long enquiryOne = insertEnquiry(
                institutionId, courseId, staffId,
                "Concurrent Student One", studentPhone
        );

        Long enquiryTwo = insertEnquiry(
                institutionId, courseId, staffId,
                "Concurrent Student Two", studentPhone
        );

        // 5. Synchronize two independent database transactions.
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        ExecutorService executor = Executors.newFixedThreadPool(2);

        TransactionTemplate transactionTemplate =
                new TransactionTemplate(transactionManager);

        try {

            Future<Boolean> first = executor.submit(() -> {
                ready.countDown();

                if (!start.await(10, TimeUnit.SECONDS)) {
                    throw new IllegalStateException(
                            "First request timed out"
                    );
                }

                return attemptAdmission(
                        transactionTemplate,
                        institutionId,
                        enquiryOne,
                        courseId,
                        staffId,
                        studentPhone,
                        "CONCURRENT-ADM-001"
                );
            });

            Future<Boolean> second = executor.submit(() -> {
                ready.countDown();

                if (!start.await(10, TimeUnit.SECONDS)) {
                    throw new IllegalStateException(
                            "Second request timed out"
                    );
                }

                return attemptAdmission(
                        transactionTemplate,
                        institutionId,
                        enquiryTwo,
                        courseId,
                        staffId,
                        studentPhone,
                        "CONCURRENT-ADM-002"
                );
            });

            // Ensure both requests are ready before releasing them.
            assertTrue(
                    ready.await(10, TimeUnit.SECONDS),
                    "Both concurrent requests should become ready"
            );

            // Release both requests together.
            start.countDown();

            boolean firstSucceeded = first.get(20, TimeUnit.SECONDS);
            boolean secondSucceeded = second.get(20, TimeUnit.SECONDS);

            int successfulAdmissions =
                    (firstSucceeded ? 1 : 0)
                            + (secondSucceeded ? 1 : 0);

            int rejectedAdmissions =
                    (firstSucceeded ? 0 : 1)
                            + (secondSucceeded ? 0 : 1);

            // 6. Verify only one admission was accepted.
            assertEquals(
                    1,
                    successfulAdmissions,
                    "Exactly one admission should succeed"
            );

            assertEquals(
                    1,
                    rejectedAdmissions,
                    "Exactly one duplicate admission should be rejected"
            );

            Long storedAdmissions = jdbcTemplate.queryForObject(
                    """
                    SELECT COUNT(*)
                    FROM admissions
                    WHERE institution_id = ?
                      AND academic_session = '2026-27'
                      AND student_phone = ?
                    """,
                    Long.class,
                    institutionId,
                    studentPhone
            );

            assertEquals(
                    1L,
                    storedAdmissions,
                    "Database must contain only one admission"
            );

        } finally {
            executor.shutdownNow();
        }
    }

    private Long insertEnquiry(
            Long institutionId,
            Long courseId,
            Long staffId,
            String name,
            String phone) {

        return jdbcTemplate.queryForObject(
                """
                INSERT INTO enquiries
                (institution_id, course_id, student_name,
                 student_phone, parent_phone, source,
                 status, created_by)
                VALUES (?, ?, ?, ?, ?, 'TEST', 'NEW', ?)
                RETURNING id
                """,
                Long.class,
                institutionId,
                courseId,
                name,
                phone,
                "8888000000",
                staffId
        );
    }

    private boolean attemptAdmission(
            TransactionTemplate transactionTemplate,
            Long institutionId,
            Long enquiryId,
            Long courseId,
            Long staffId,
            String studentPhone,
            String admissionNumber) {

        try {

            transactionTemplate.executeWithoutResult(status -> {

                jdbcTemplate.update(
                        """
                        INSERT INTO admissions
                        (institution_id, enquiry_id, course_id,
                         student_name, student_phone,
                         academic_session, admission_number,
                         status, created_by)
                        VALUES (?, ?, ?, ?, ?, ?, ?, 'ACTIVE', ?)
                        """,
                        institutionId,
                        enquiryId,
                        courseId,
                        "Concurrent Test Student",
                        studentPhone,
                        "2026-27",
                        admissionNumber,
                        staffId
                );
            });

            return true;

        } catch (DataIntegrityViolationException exception) {
            return false;
        }
    }
}

package com.admitflow;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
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
class V4SchemaTests {

    @Container
    static final PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:17-alpine")
                    .withDatabaseName("admitflow_v4_test")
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

    @BeforeEach
    void setUp() {
        institutionA = insertInstitution("Tenant A", "V4-TENANT-A");
        courseA = insertCourse(institutionA, "Course A", "V4-COURSE-A");
    }

    @Test
    void predefinedStaffRolesExist() {
        String[] roles = {
                "ADMIN", "COUNSELLOR", "ACADEMIC", "ACCOUNTS", "DIRECTOR"
        };

        for (String role : roles) {
            Integer count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM staff_roles WHERE code = ?",
                    Integer.class,
                    role
            );
            assertEquals(1, count, "Missing role: " + role);
        }
    }

    @Test
    void staffUserCannotReferenceUnknownRole() {
        assertThrows(DataIntegrityViolationException.class, () ->
                jdbcTemplate.update(
                        """
                        INSERT INTO staff_users
                        (institution_id, full_name, email,
                         password_hash, role, active)
                        VALUES (?, 'Test Staff', 'unknown-role@test.local',
                                'test-hash', 'UNKNOWN_ROLE', TRUE)
                        """,
                        institutionA
                )
        );
    }

    @Test
    void validStarBatchCanBeCreatedForItsInstitutionAndCourse() {
        insertBatch(
                institutionA, courseA,
                "STAR", 60, "V4-STAR-001"
        );

        Integer count = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*) FROM batches
                WHERE institution_id = ?
                  AND course_id = ?
                  AND batch_type = 'STAR'
                  AND capacity = 60
                """,
                Integer.class,
                institutionA,
                courseA
        );

        assertEquals(1, count);
    }

    @Test
    void batchCannotReferenceAnotherInstitutionsCourse() {
        Long institutionB = insertInstitution(
                "Tenant B", "V4-TENANT-B"
        );
        Long courseB = insertCourse(
                institutionB, "Course B", "V4-COURSE-B"
        );

        assertThrows(DataIntegrityViolationException.class, () ->
                insertBatch(
                        institutionA, courseB,
                        "REGULAR", 120, "V4-CROSS-TENANT"
                )
        );
    }

    @Test
    void starBatchCannotExceedSixtyStudents() {
        assertThrows(DataIntegrityViolationException.class, () ->
                insertBatch(
                        institutionA, courseA,
                        "STAR", 61, "V4-STAR-INVALID"
                )
        );
    }

    @Test
    void regularBatchCannotExceedOneHundredTwentyStudents() {
        assertThrows(DataIntegrityViolationException.class, () ->
                insertBatch(
                        institutionA, courseA,
                        "REGULAR", 121, "V4-REGULAR-INVALID"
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

    private void insertBatch(
            Long institutionId,
            Long courseId,
            String type,
            int capacity,
            String code) {

        jdbcTemplate.update(
                """
                INSERT INTO batches
                (institution_id, course_id, academic_session,
                 code, name, batch_type, capacity, active)
                VALUES (?, ?, '2026-27', ?, ?, ?, ?, TRUE)
                """,
                institutionId,
                courseId,
                code,
                code,
                type,
                capacity
        );
    }
}
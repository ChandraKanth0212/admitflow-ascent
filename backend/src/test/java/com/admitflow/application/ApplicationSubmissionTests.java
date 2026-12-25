package com.admitflow.application;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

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
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@ActiveProfiles("test")
@Transactional
class ApplicationSubmissionTests {

    @Container
    static final PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:17-alpine")
                    .withDatabaseName("admitflow_application_test")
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

    @Autowired
    private ObjectMapper objectMapper;

    private Long institutionId;
    private Long activeCourseId;
    private Long inactiveCourseId;

    @BeforeEach
    void setUp() {
        institutionId = insertInstitution(
                "Application Test Institution", "APPLICATION-TEST"
        );

        activeCourseId = insertCourse(
                institutionId, "Application Course", "APP-COURSE", true
        );

        inactiveCourseId = insertCourse(
                institutionId, "Inactive Course", "INACTIVE-COURSE", false
        );
    }

    @Test
    void publicApplicantCanSubmitApplication() throws Exception {
        MvcResult result = submit(
                activeCourseId, "2026-27", "+91 98765-43210"
        )
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.status").value("SUBMITTED"))
        .andExpect(jsonPath("$.data.applicationToken").isNotEmpty())
        .andReturn();

        JsonNode response = objectMapper.readTree(
                result.getResponse().getContentAsString()
        );

        long applicationId = response.path("data").path("id").asLong();
        String token = response.path("data")
                .path("applicationToken").asText();

        var stored = jdbcTemplate.queryForMap(
                """
                SELECT student_phone, normalized_student_phone,
                       access_token_hash
                FROM applications
                WHERE id = ?
                """,
                applicationId
        );

        assertEquals("+91 98765-43210", stored.get("student_phone"));
        assertEquals("9876543210", stored.get("normalized_student_phone"));
        assertNotEquals(token, stored.get("access_token_hash"));
    }

    @Test
    void duplicateNormalizedPhoneInSameSessionReturnsConflict()
            throws Exception {
        submit(activeCourseId, "2026-27", "+91 98765-43210")
                .andExpect(status().isCreated());

        submit(activeCourseId, "2026-27", "9876543210")
                .andExpect(status().isConflict());
    }

    @Test
    void samePhoneCanSubmitInDifferentAcademicSessions()
            throws Exception {
        submit(activeCourseId, "2026-27", "9876543210")
                .andExpect(status().isCreated());

        submit(activeCourseId, "2027-28", "+91 98765-43210")
                .andExpect(status().isCreated());
    }

    @Test
    void invalidPhoneReturnsBadRequest() throws Exception {
        submit(activeCourseId, "2026-27", "12345")
                .andExpect(status().isBadRequest());
    }

    @Test
    void inactiveCourseCannotReceiveApplication() throws Exception {
        submit(inactiveCourseId, "2026-27", "9876543210")
                .andExpect(status().isNotFound());
    }

    @Test
    void unknownCourseCannotReceiveApplication() throws Exception {
        submit(999999999L, "2026-27", "9876543210")
                .andExpect(status().isNotFound());
    }

    @Test
    void applicationSubmissionStillRequiresCsrfToken()
            throws Exception {
        String body = """
                {
                    "courseId": %d,
                    "academicSession": "2026-27",
                    "studentName": "CSRF Test Student",
                    "studentPhone": "9876543210"
                }
                """.formatted(activeCourseId);

        mockMvc.perform(
                post("/api/v1/applications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
        )
        .andExpect(status().isForbidden());
    }

    private org.springframework.test.web.servlet.ResultActions submit(
            Long courseId,
            String academicSession,
            String phone) throws Exception {

        String body = """
                {
                    "courseId": %d,
                    "academicSession": "%s",
                    "studentName": "Application Test Student",
                    "studentPhone": "%s",
                    "parentPhone": "8888888888",
                    "studentEmail": "applicant@example.test"
                }
                """.formatted(courseId, academicSession, phone);

        return mockMvc.perform(
                post("/api/v1/applications")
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
            String code,
            boolean active) {

        return jdbcTemplate.queryForObject(
                """
                INSERT INTO courses
                (institution_id, name, code, active)
                VALUES (?, ?, ?, ?)
                RETURNING id
                """,
                Long.class,
                institutionId,
                name,
                code,
                active
        );
    }
}
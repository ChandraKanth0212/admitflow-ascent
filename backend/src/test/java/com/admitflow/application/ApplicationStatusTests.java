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

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@ActiveProfiles("test")
@Transactional
class ApplicationStatusTests {

    @Container
    static final PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:17-alpine")
                    .withDatabaseName("admitflow_status_test")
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

    private Long courseId;

    private record SubmittedApplication(Long id, String token) {}

    @BeforeEach
    void setUp() {
        Long institutionId = jdbcTemplate.queryForObject(
                """
                INSERT INTO institutions (name, code, active)
                VALUES ('Status Test Institution', 'STATUS-TEST', TRUE)
                RETURNING id
                """,
                Long.class
        );

        courseId = jdbcTemplate.queryForObject(
                """
                INSERT INTO courses (institution_id, name, code, active)
                VALUES (?, 'Status Test Course', 'STATUS-COURSE', TRUE)
                RETURNING id
                """,
                Long.class,
                institutionId
        );
    }

    @Test
    void applicantCanRetrieveStatusWithCorrectToken() throws Exception {
        SubmittedApplication application = submitApplication();

        mockMvc.perform(
                get("/api/v1/applications/{id}", application.id())
                        .header("X-Application-Token", application.token())
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.id").value(application.id()))
        .andExpect(jsonPath("$.data.studentName")
                .value("Status Test Student"))
        .andExpect(jsonPath("$.data.courseName")
                .value("Status Test Course"))
        .andExpect(jsonPath("$.data.academicSession").value("2026-27"))
        .andExpect(jsonPath("$.data.status").value("SUBMITTED"))
        .andExpect(jsonPath("$.data.applicationToken").doesNotExist())
        .andExpect(jsonPath("$.data.accessTokenHash").doesNotExist());
    }

    @Test
    void missingTokenCannotRetrieveStatus() throws Exception {
        SubmittedApplication application = submitApplication();

        mockMvc.perform(
                get("/api/v1/applications/{id}", application.id())
        )
        .andExpect(status().isNotFound());
    }

    @Test
    void incorrectTokenCannotRetrieveStatus() throws Exception {
        SubmittedApplication application = submitApplication();

        mockMvc.perform(
                get("/api/v1/applications/{id}", application.id())
                        .header("X-Application-Token", "incorrect-token")
        )
        .andExpect(status().isNotFound());
    }

    @Test
    void tokenCannotAccessAnotherApplication() throws Exception {
        SubmittedApplication first = submitApplication();
        SubmittedApplication second = submitApplication();

        mockMvc.perform(
                get("/api/v1/applications/{id}", second.id())
                        .header("X-Application-Token", first.token())
        )
        .andExpect(status().isNotFound());
    }

    @Test
    void unknownApplicationIdReturnsNotFound() throws Exception {
        mockMvc.perform(
                get("/api/v1/applications/{id}", 999999999L)
                        .header("X-Application-Token", "some-token")
        )
        .andExpect(status().isNotFound());
    }

    private SubmittedApplication submitApplication() throws Exception {
        String body = """
                {
                    "courseId": %d,
                    "academicSession": "2026-27",
                    "studentName": "Status Test Student",
                    "studentPhone": "%s"
                }
                """.formatted(courseId, randomPhone());

        MvcResult result = mockMvc.perform(
                post("/api/v1/applications")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
        )
        .andExpect(status().isCreated())
        .andReturn();

        JsonNode json = objectMapper.readTree(
                result.getResponse().getContentAsString()
        );

        return new SubmittedApplication(
                json.path("data").path("id").asLong(),
                json.path("data").path("applicationToken").asText()
        );
    }

    private String randomPhone() {
        return "98765" + String.format(
                "%05d",
                System.nanoTime() % 100000
        );
    }
}
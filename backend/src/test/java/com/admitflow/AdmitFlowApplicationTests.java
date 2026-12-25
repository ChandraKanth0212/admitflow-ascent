
package com.admitflow;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@ActiveProfiles("test")
@Transactional
class AdmitFlowApplicationTests {

    @Container
    static final PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:17-alpine")
                    .withDatabaseName("admitflow_test")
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
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ObjectMapper objectMapper;

    private Long institutionAId;
    private Long institutionBId;

    private Long staffAId;
    private Long staffBId;

    private Long courseAId;
    private Long courseBId;

    private String tenantA() {
        return "TENANT-A|admin-a@example.test";
    }

    private String tenantB() {
        return "TENANT-B|admin-b@example.test";
    }

    @BeforeEach
    void setUp() {

        institutionAId = insertInstitution("Tenant A", "TENANT-A");
        institutionBId = insertInstitution("Tenant B", "TENANT-B");

        staffAId = insertStaff(
                institutionAId,
                "Admin A",
                "admin-a@example.test"
        );

        staffBId = insertStaff(
                institutionBId,
                "Admin B",
                "admin-b@example.test"
        );

        courseAId = insertCourse(
                institutionAId,
                "Tenant A Course",
                "COURSE-A"
        );

        courseBId = insertCourse(
                institutionBId,
                "Tenant B Course",
                "COURSE-B"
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

    private Long insertStaff(
            Long institutionId,
            String name,
            String email) {

        return jdbcTemplate.queryForObject(
                """
                INSERT INTO staff_users
                (institution_id, full_name, email,
                 password_hash, role, active)
                VALUES (?, ?, ?, ?, 'ADMIN', TRUE)
                RETURNING id
                """,
                Long.class,
                institutionId,
                name,
                email,
                passwordEncoder.encode("test-password-123456")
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
                "8888888888",
                staffId
        );
    }

    private Long createEnquiryThroughApi(
            String identity,
            Long courseId,
            String name,
            String phone) throws Exception {

        String body = """
                {
                    "courseId": %d,
                    "studentName": "%s",
                    "studentPhone": "%s",
                    "parentPhone": "8888888888",
                    "studentEmail": "student@example.test",
                    "source": "TEST",
                    "notes": "Automated integration test"
                }
                """.formatted(courseId, name, phone);

        MvcResult result = mockMvc.perform(
                post("/api/v1/enquiries")
                        .with(user(identity).roles("ADMIN"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andReturn();

        JsonNode json = objectMapper.readTree(
                result.getResponse().getContentAsString()
        );

        return json.get("data").get("id").asLong();
    }

    private void convertEnquiry(
            String identity,
            Long enquiryId,
            String session,
            String admissionNumber,
            int expectedStatus) throws Exception {

        String body = """
                {
                    "academicSession": "%s",
                    "admissionNumber": "%s"
                }
                """.formatted(session, admissionNumber);

        mockMvc.perform(
                post("/api/v1/enquiries/{id}/admission", enquiryId)
                        .with(user(identity).roles("ADMIN"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
        )
        .andExpect(status().is(expectedStatus));
    }

    // TEST 1: Spring Boot and PostgreSQL context.
    @Test
    void contextLoads() {
        assertTrue(postgres.isRunning());
    }

    // TEST 2: Anonymous users cannot access protected APIs.
    @Test
    void unauthenticatedUserCannotAccessCourses() throws Exception {

        mockMvc.perform(get("/api/v1/courses"))
                .andExpect(status().isUnauthorized());
    }

    // TEST 3: Users see only their institution's courses.
    @Test
    void userCanOnlySeeOwnInstitutionCourses() throws Exception {

        mockMvc.perform(
                get("/api/v1/courses")
                        .with(user(tenantA()).roles("ADMIN"))
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.length()").value(1))
        .andExpect(jsonPath("$.data[0].code").value("COURSE-A"));
    }

    // TEST 4: Foreign institution courses cannot be used.
    @Test
    void userCannotCreateEnquiryUsingAnotherInstitutionsCourse()
            throws Exception {

        String body = """
                {
                    "courseId": %d,
                    "studentName": "Cross Tenant Student",
                    "studentPhone": "7777777777",
                    "parentPhone": "8888888888"
                }
                """.formatted(courseBId);

        mockMvc.perform(
                post("/api/v1/enquiries")
                        .with(user(tenantA()).roles("ADMIN"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
        )
        .andExpect(status().isNotFound());
    }

    // TEST 5: Foreign institution enquiries cannot be retrieved.
    @Test
    void userCannotRetrieveAnotherInstitutionsEnquiry()
            throws Exception {

        Long foreignEnquiry = insertEnquiry(
                institutionBId,
                courseBId,
                staffBId,
                "Foreign Student",
                "7777777777"
        );

        mockMvc.perform(
                get("/api/v1/enquiries/{id}", foreignEnquiry)
                        .with(user(tenantA()).roles("ADMIN"))
        )
        .andExpect(status().isNotFound());
    }

    // TEST 6: Enquiry lists are institution-scoped.
    @Test
    void enquiryListContainsOnlyOwnInstitutionRecords()
            throws Exception {

        insertEnquiry(
                institutionAId,
                courseAId,
                staffAId,
                "Tenant A Student",
                "7777777701"
        );

        insertEnquiry(
                institutionBId,
                courseBId,
                staffBId,
                "Tenant B Student",
                "7777777702"
        );

        mockMvc.perform(
                get("/api/v1/enquiries")
                        .with(user(tenantA()).roles("ADMIN"))
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.totalElements").value(1))
        .andExpect(jsonPath("$.data.items[0].studentName")
                .value("Tenant A Student"));
    }

    // TEST 7: Enquiry creation and admission conversion.
    @Test
    void staffCanCreateAndConvertEnquiry() throws Exception {

        Long enquiryId = createEnquiryThroughApi(
                tenantA(),
                courseAId,
                "Integration Student",
                "7777777703"
        );

        convertEnquiry(
                tenantA(),
                enquiryId,
                "2026-27",
                "INT-ADM-001",
                200
        );

        mockMvc.perform(
                get("/api/v1/enquiries/{id}", enquiryId)
                        .with(user(tenantA()).roles("ADMIN"))
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.status").value("CONVERTED"));
    }

    // TEST 8: The same enquiry cannot be converted twice.
    @Test
    void sameEnquiryCannotBeConvertedTwice() throws Exception {

        Long enquiryId = createEnquiryThroughApi(
                tenantA(),
                courseAId,
                "Duplicate Conversion Student",
                "7777777704"
        );

        convertEnquiry(
                tenantA(),
                enquiryId,
                "2026-27",
                "INT-ADM-002",
                200
        );

        convertEnquiry(
                tenantA(),
                enquiryId,
                "2026-27",
                "INT-ADM-003",
                409
        );
    }

    // TEST 9: Duplicate student phone in the same session is rejected.
    @Test
    void sameStudentPhoneCannotBeAdmittedTwiceInSession()
            throws Exception {

        Long first = createEnquiryThroughApi(
                tenantA(),
                courseAId,
                "First Student",
                "7777777705"
        );

        Long second = createEnquiryThroughApi(
                tenantA(),
                courseAId,
                "Second Student",
                "7777777705"
        );

        convertEnquiry(
                tenantA(),
                first,
                "2026-27",
                "INT-ADM-004",
                200
        );

        convertEnquiry(
                tenantA(),
                second,
                "2026-27",
                "INT-ADM-005",
                409
        );
    }

    // TEST 10: Actual password authentication and session persistence.
    @Test
    void realStaffLoginCreatesAuthenticatedSession() throws Exception {

        MvcResult csrfResult = mockMvc.perform(
                get("/api/v1/auth/csrf")
        )
        .andExpect(status().isOk())
        .andReturn();

        JsonNode csrfJson = objectMapper.readTree(
                csrfResult.getResponse().getContentAsString()
        );

        String csrfToken = csrfJson.get("data").asText();

        MockHttpSession session =
                (MockHttpSession) csrfResult.getRequest().getSession(false);

        assertNotNull(session);

        String loginBody = """
                {
                    "institutionCode": "TENANT-A",
                    "email": "admin-a@example.test",
                    "password": "test-password-123456"
                }
                """;

        mockMvc.perform(
                post("/api/v1/auth/login")
                        .session(session)
                        .header("X-CSRF-TOKEN", csrfToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody)
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true));

        mockMvc.perform(
                get("/api/v1/courses")
                        .session(session)
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.length()").value(1))
        .andExpect(jsonPath("$.data[0].code").value("COURSE-A"));
    }

    // TEST 11: Login without CSRF protection is rejected.
    @Test
    void loginRejectsRequestWithoutCsrfToken() throws Exception {

        mockMvc.perform(
                post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}")
        )
        .andExpect(status().isForbidden());
    }

    // TEST 12: Authenticated staff can log out.
    @Test
    void authenticatedStaffCanLogoutSuccessfully() throws Exception {

        // Get initial CSRF token and session.
        MvcResult csrfResult = mockMvc.perform(
                get("/api/v1/auth/csrf")
        )
        .andExpect(status().isOk())
        .andReturn();

        JsonNode csrfJson = objectMapper.readTree(
                csrfResult.getResponse().getContentAsString()
        );

        String csrfToken = csrfJson.get("data").asText();

        MockHttpSession session =
                (MockHttpSession) csrfResult.getRequest().getSession(false);

        assertNotNull(session);

        // Login using the real test account.
        String loginBody = """
                {
                    "institutionCode": "TENANT-A",
                    "email": "admin-a@example.test",
                    "password": "test-password-123456"
                }
                """;

        mockMvc.perform(
                post("/api/v1/auth/login")
                        .session(session)
                        .header("X-CSRF-TOKEN", csrfToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody)
        )
        .andExpect(status().isOk());

        // Obtain a fresh CSRF token after login.
        MvcResult freshCsrfResult = mockMvc.perform(
                get("/api/v1/auth/csrf")
                        .session(session)
        )
        .andExpect(status().isOk())
        .andReturn();

        JsonNode freshCsrfJson = objectMapper.readTree(
                freshCsrfResult.getResponse().getContentAsString()
        );

        String freshToken = freshCsrfJson.get("data").asText();

        // Logout.
        mockMvc.perform(
                post("/api/v1/auth/logout")
                        .session(session)
                        .header("X-CSRF-TOKEN", freshToken)
        )
        .andExpect(status().isNoContent());
    }
@Test
void admissionsListContainsOnlyOwnInstitutionRecords()
        throws Exception {

    Long enquiryA = insertEnquiry(
            institutionAId,
            courseAId,
            staffAId,
            "Tenant A Admission Student",
            "7777777711"
    );

    Long enquiryB = insertEnquiry(
            institutionBId,
            courseBId,
            staffBId,
            "Tenant B Admission Student",
            "7777777722"
    );

    jdbcTemplate.update(
            """
            INSERT INTO admissions
            (institution_id, enquiry_id, course_id, student_name,
             student_phone, academic_session, admission_number,
             status, created_by)
            VALUES (?, ?, ?, ?, ?, ?, ?, 'ACTIVE', ?)
            """,
            institutionAId, enquiryA, courseAId,
            "Tenant A Admission Student", "7777777711",
            "2026-27", "TEN-A-ADM-001", staffAId
    );

    jdbcTemplate.update(
            """
            INSERT INTO admissions
            (institution_id, enquiry_id, course_id, student_name,
             student_phone, academic_session, admission_number,
             status, created_by)
            VALUES (?, ?, ?, ?, ?, ?, ?, 'ACTIVE', ?)
            """,
            institutionBId, enquiryB, courseBId,
            "Tenant B Admission Student", "7777777722",
            "2026-27", "TEN-B-ADM-001", staffBId
    );

    mockMvc.perform(
            get("/api/v1/admissions")
                    .with(user(tenantA()).roles("ADMIN"))
    )
    .andExpect(status().isOk())
    .andExpect(jsonPath("$.data.length()").value(1))
    .andExpect(jsonPath("$.data[0].admissionNumber")
            .value("TEN-A-ADM-001"));
}
}

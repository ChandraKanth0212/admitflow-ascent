package com.admitflow.application;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@ActiveProfiles("test")
@Transactional
class ApplicationDocumentUploadTests {

    private static final Path UPLOAD_DIRECTORY = Path.of(
            System.getProperty("java.io.tmpdir"),
            "admitflow-upload-tests-" + UUID.randomUUID()
    );

    @Container
    static final PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:17-alpine")
                    .withDatabaseName("admitflow_document_upload_test")
                    .withUsername("test_user")
                    .withPassword("test_password");

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add(
                "admitflow.upload.directory",
                () -> UPLOAD_DIRECTORY.toString()
        );
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    private Long courseId;

    private record Applicant(Long id, String token) {}

    @BeforeEach
    void setUp() {
        Long institutionId = jdbcTemplate.queryForObject(
                """
                INSERT INTO institutions (name, code, active)
                VALUES ('Upload Test Institution', ?, TRUE)
                RETURNING id
                """,
                Long.class,
                "UPLOAD-" + UUID.randomUUID()
        );

        courseId = jdbcTemplate.queryForObject(
                """
                INSERT INTO courses (institution_id, name, code, active)
                VALUES (?, 'Upload Test Course', ?, TRUE)
                RETURNING id
                """,
                Long.class,
                institutionId,
                "COURSE-" + UUID.randomUUID()
        );
    }

    @AfterEach
    void cleanUploadDirectory() throws IOException {
        if (Files.exists(UPLOAD_DIRECTORY)) {
            try (var paths = Files.walk(UPLOAD_DIRECTORY)) {
                paths.sorted(Comparator.reverseOrder())
                        .forEach(path -> {
                            try {
                                Files.deleteIfExists(path);
                            } catch (IOException exception) {
                                throw new IllegalStateException(
                                        "Could not clean upload test file",
                                        exception
                                );
                            }
                        });
            }
        }
    }

    @Test
    void applicantCanUploadPdfWithValidToken() throws Exception {
        Applicant applicant = submitApplication();

        MockMultipartFile file = validPdf();

        MvcResult result = mockMvc.perform(
                multipart(
                        "/api/v1/applications/{id}/documents",
                        applicant.id()
                )
                .file(file)
                .param("documentType", "IDENTITY_PROOF")
                .header("X-Application-Token", applicant.token())
                .with(csrf())
        )
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.documentType").value("IDENTITY_PROOF"))
        .andExpect(jsonPath("$.data.status").value("PENDING"))
        .andExpect(jsonPath("$.data.originalFilename").value("identity.pdf"))
        .andExpect(jsonPath("$.data.contentType").value("application/pdf"))
        .andExpect(jsonPath("$.data.storageKey").doesNotExist())
        .andExpect(jsonPath("$.data.sha256").doesNotExist())
        .andReturn();

        JsonNode response = objectMapper.readTree(
                result.getResponse().getContentAsString()
        );

        long documentId = response.path("data").path("id").asLong();

        Map<String, Object> stored = jdbcTemplate.queryForMap(
                """
                SELECT storage_key, sha256, file_size, status
                FROM application_documents
                WHERE id = ?
                """,
                documentId
        );

        String storageKey = (String) stored.get("storage_key");
        Path storedFile = UPLOAD_DIRECTORY.resolve(storageKey);

        assertTrue(Files.exists(storedFile));
        assertEquals(64, ((String) stored.get("sha256")).length());
        assertEquals("PENDING", stored.get("status"));
        assertEquals(file.getSize(), ((Number) stored.get("file_size")).longValue());
    }

    @Test
    void incorrectApplicationTokenCannotUpload() throws Exception {
        Applicant applicant = submitApplication();

        mockMvc.perform(
                multipart(
                        "/api/v1/applications/{id}/documents",
                        applicant.id()
                )
                .file(validPdf())
                .param("documentType", "IDENTITY_PROOF")
                .header("X-Application-Token", "wrong-token")
                .with(csrf())
        )
        .andExpect(status().isNotFound());

        assertEquals(0, documentCount(applicant.id()));
        assertFalse(Files.exists(UPLOAD_DIRECTORY));
    }

    @Test
    void missingApplicationTokenCannotUpload() throws Exception {
        Applicant applicant = submitApplication();

        mockMvc.perform(
                multipart(
                        "/api/v1/applications/{id}/documents",
                        applicant.id()
                )
                .file(validPdf())
                .param("documentType", "IDENTITY_PROOF")
                .with(csrf())
        )
        .andExpect(status().isNotFound());

        assertEquals(0, documentCount(applicant.id()));
        assertFalse(Files.exists(UPLOAD_DIRECTORY));
    }

    @Test
    void invalidFileSignatureIsRejected() throws Exception {
        Applicant applicant = submitApplication();

        MockMultipartFile fakePdf = new MockMultipartFile(
                "file",
                "fake.pdf",
                "application/pdf",
                "This is not a PDF".getBytes()
        );

        mockMvc.perform(
                multipart(
                        "/api/v1/applications/{id}/documents",
                        applicant.id()
                )
                .file(fakePdf)
                .param("documentType", "IDENTITY_PROOF")
                .header("X-Application-Token", applicant.token())
                .with(csrf())
        )
        .andExpect(status().isUnsupportedMediaType());

        assertEquals(0, documentCount(applicant.id()));
    }

    @Test
    void checklistDocumentTypeIsNotRequiredToBePreconfigured()
            throws Exception {
        Applicant applicant = submitApplication();

        mockMvc.perform(
                multipart(
                        "/api/v1/applications/{id}/documents",
                        applicant.id()
                )
                .file(validPdf())
                .param("documentType", "ADDITIONAL_OPTIONAL_DOCUMENT")
                .header("X-Application-Token", applicant.token())
                .with(csrf())
        )
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.data.documentType")
                .value("ADDITIONAL_OPTIONAL_DOCUMENT"));
    }

    @Test
    void uploadStillRequiresCsrfToken() throws Exception {
        Applicant applicant = submitApplication();

        mockMvc.perform(
                multipart(
                        "/api/v1/applications/{id}/documents",
                        applicant.id()
                )
                .file(validPdf())
                .param("documentType", "IDENTITY_PROOF")
                .header("X-Application-Token", applicant.token())
        )
        .andExpect(status().isForbidden());

        assertEquals(0, documentCount(applicant.id()));
    }

    private Applicant submitApplication() throws Exception {
        String phone = "9876543210";

        String body = """
                {
                    "courseId": %d,
                    "academicSession": "2026-27",
                    "studentName": "Upload Test Student",
                    "studentPhone": "%s"
                }
                """.formatted(courseId, phone);

        MvcResult result = mockMvc.perform(
                post("/api/v1/applications")
                        .with(csrf())
                        .contentType("application/json")
                        .content(body)
        )
        .andExpect(status().isCreated())
        .andReturn();

        JsonNode json = objectMapper.readTree(
                result.getResponse().getContentAsString()
        );

        return new Applicant(
                json.path("data").path("id").asLong(),
                json.path("data").path("applicationToken").asText()
        );
    }

    private MockMultipartFile validPdf() {
        return new MockMultipartFile(
                "file",
                "identity.pdf",
                "application/pdf",
                "%PDF-1.7\nTest identity document".getBytes()
        );
    }

    private int documentCount(Long applicationId) {
        return jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*) FROM application_documents
                WHERE application_id = ?
                """,
                Integer.class,
                applicationId
        );
    }
}
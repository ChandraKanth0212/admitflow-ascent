package com.admitflow.application;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.*;

class DocumentStorageServiceTests {

    @TempDir
    Path tempDirectory;

    @Test
    void storesValidPdfOutsideApplicationDirectory() throws Exception {
        DocumentStorageService storage =
                new DocumentStorageService(tempDirectory.toString(), 1024);

        byte[] content = "%PDF-1.7 test document".getBytes();

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "identity.pdf",
                "application/pdf",
                content
        );

        DocumentStorageService.StoredFile stored = storage.store(file);

        assertTrue(Files.exists(
                tempDirectory.resolve(stored.storageKey())
        ));

        assertEquals("identity.pdf", stored.originalFilename());
        assertEquals("application/pdf", stored.contentType());
        assertEquals(content.length, stored.fileSize());

        String expectedHash = HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256").digest(content)
        );

        assertEquals(expectedHash, stored.sha256());
    }

    @Test
    void storesValidJpeg() {
        DocumentStorageService storage =
                new DocumentStorageService(tempDirectory.toString(), 1024);

        byte[] jpeg = {
                (byte) 0xFF, (byte) 0xD8, (byte) 0xFF,
                0x00, 0x01, 0x02
        };

        MockMultipartFile file = new MockMultipartFile(
                "file", "photo.jpg", "image/jpeg", jpeg
        );

        DocumentStorageService.StoredFile stored = storage.store(file);

        assertEquals("image/jpeg", stored.contentType());
        assertTrue(Files.exists(
                tempDirectory.resolve(stored.storageKey())
        ));
    }

    @Test
    void storesValidPng() {
        DocumentStorageService storage =
                new DocumentStorageService(tempDirectory.toString(), 1024);

        byte[] png = {
                (byte) 0x89, 0x50, 0x4E, 0x47,
                0x0D, 0x0A, 0x1A, 0x0A,
                0x00, 0x01
        };

        MockMultipartFile file = new MockMultipartFile(
                "file", "photo.png", "image/png", png
        );

        DocumentStorageService.StoredFile stored = storage.store(file);

        assertEquals("image/png", stored.contentType());
    }

    @Test
    void rejectsFakePdfWithIncorrectSignature() {
        DocumentStorageService storage =
                new DocumentStorageService(tempDirectory.toString(), 1024);

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "fake.pdf",
                "application/pdf",
                "This is not a PDF".getBytes()
        );

        assertThrows(
                ResponseStatusException.class,
                () -> storage.store(file)
        );
    }

    @Test
    void rejectsMimeTypeThatDoesNotMatchFileSignature() {
        DocumentStorageService storage =
                new DocumentStorageService(tempDirectory.toString(), 1024);

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "document.pdf",
                "image/png",
                "%PDF-1.7 test".getBytes()
        );

        assertThrows(
                ResponseStatusException.class,
                () -> storage.store(file)
        );
    }

    @Test
    void rejectsFilesLargerThanConfiguredLimit() {
        DocumentStorageService storage =
                new DocumentStorageService(tempDirectory.toString(), 5);

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "large.pdf",
                "application/pdf",
                "%PDF-1.7 test".getBytes()
        );

        assertThrows(
                ResponseStatusException.class,
                () -> storage.store(file)
        );
    }

    @Test
    void sanitizesPathFromOriginalFilename() {
        DocumentStorageService storage =
                new DocumentStorageService(tempDirectory.toString(), 1024);

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "../../identity.pdf",
                "application/pdf",
                "%PDF-1.7 test".getBytes()
        );

        DocumentStorageService.StoredFile stored = storage.store(file);

        assertEquals("identity.pdf", stored.originalFilename());
    }

    @Test
    void canDeleteStoredFile() {
        DocumentStorageService storage =
                new DocumentStorageService(tempDirectory.toString(), 1024);

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "identity.pdf",
                "application/pdf",
                "%PDF-1.7 test".getBytes()
        );

        DocumentStorageService.StoredFile stored = storage.store(file);
        Path storedPath = tempDirectory.resolve(stored.storageKey());

        assertTrue(Files.exists(storedPath));

        storage.delete(stored.storageKey());

        assertFalse(Files.exists(storedPath));
    }
}
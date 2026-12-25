package com.admitflow.application;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;

@Component
public class DocumentStorageService {

    private static final long DATABASE_MAX_BYTES = 10L * 1024 * 1024;

    private final Path rootDirectory;
    private final long maxBytes;

    public DocumentStorageService(
            @Value("${admitflow.upload.directory:${ADMITFLOW_UPLOAD_DIR:}}") String configuredDirectory,
            @Value("${admitflow.upload.max-bytes:10485760}") long maxBytes) {

        if (maxBytes < 1 || maxBytes > DATABASE_MAX_BYTES) {
            throw new IllegalArgumentException(
                    "Upload limit must be between 1 byte and 10 MB"
            );
        }

        String directory = configuredDirectory == null
                ? ""
                : configuredDirectory.trim();

        this.rootDirectory = (directory.isBlank()
                ? Path.of(
                        System.getProperty("user.home"),
                        ".admitflow",
                        "uploads"
                )
                : Path.of(directory))
                .toAbsolutePath()
                .normalize();

        this.maxBytes = maxBytes;
    }

    public record StoredFile(
            String storageKey,
            String originalFilename,
            String contentType,
            long fileSize,
            String sha256
    ) {}

    public StoredFile store(MultipartFile file) {

        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A non-empty document file is required"
            );
        }

        if (file.getSize() > maxBytes) {
            throw new ResponseStatusException(
                    HttpStatus.PAYLOAD_TOO_LARGE,
                    "Document exceeds the 10 MB upload limit"
            );
        }

        String originalFilename = sanitizeFilename(
                file.getOriginalFilename()
        );

        byte[] bytes;

        try {
            bytes = file.getBytes();
        } catch (IOException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Unable to read uploaded document"
            );
        }

        if (bytes.length == 0 || bytes.length > maxBytes) {
            throw new ResponseStatusException(
                    HttpStatus.PAYLOAD_TOO_LARGE,
                    "Invalid document size"
            );
        }

        String detectedType = detectContentType(bytes);

        if (detectedType == null
                || file.getContentType() == null
                || !detectedType.equalsIgnoreCase(file.getContentType())) {

            throw new ResponseStatusException(
                    HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                    "Only valid PDF, JPEG and PNG documents are accepted"
            );
        }

        String storageKey = UUID.randomUUID().toString();
        Path temporaryFile = null;

        try {
            Files.createDirectories(rootDirectory);

            temporaryFile = Files.createTempFile(
                    rootDirectory,
                    ".admitflow-",
                    ".tmp"
            );

            Path destination = rootDirectory
                    .resolve(storageKey)
                    .normalize();

            if (!destination.getParent().equals(rootDirectory)) {
                throw new IOException("Invalid storage destination");
            }

            Files.write(temporaryFile, bytes);

            try {
                Files.move(
                        temporaryFile,
                        destination,
                        StandardCopyOption.ATOMIC_MOVE
                );
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temporaryFile, destination);
            }

            return new StoredFile(
                    storageKey,
                    originalFilename,
                    detectedType,
                    bytes.length,
                    sha256(bytes)
            );

        } catch (IOException exception) {
            if (temporaryFile != null) {
                try {
                    Files.deleteIfExists(temporaryFile);
                } catch (IOException ignored) {
                    // Best-effort cleanup.
                }
            }

            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Document could not be stored"
            );
        }
    }

    public void delete(String storageKey) {
        if (storageKey == null || storageKey.isBlank()) {
            return;
        }

        try {
            UUID.fromString(storageKey);

            Path target = rootDirectory
                    .resolve(storageKey)
                    .normalize();

            if (target.getParent().equals(rootDirectory)) {
                Files.deleteIfExists(target);
            }
        } catch (IllegalArgumentException | IOException ignored) {
            // Do not expose filesystem details to API callers.
        }
    }

    private String sanitizeFilename(String filename) {
        if (filename == null || filename.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Original filename is required"
            );
        }

        String safe = filename.replace('\\', '/');
        safe = safe.substring(safe.lastIndexOf('/') + 1);
        safe = safe.replaceAll("[\\p{Cntrl}]", "_");

        if (safe.isBlank() || safe.length() > 255) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid document filename"
            );
        }

        return safe;
    }

    private String detectContentType(byte[] bytes) {

        // PDF signature: %PDF-
        if (bytes.length >= 5
                && bytes[0] == '%'
                && bytes[1] == 'P'
                && bytes[2] == 'D'
                && bytes[3] == 'F'
                && bytes[4] == '-') {
            return "application/pdf";
        }

        // JPEG signature: FF D8 FF
        if (bytes.length >= 3
                && (bytes[0] & 0xFF) == 0xFF
                && (bytes[1] & 0xFF) == 0xD8
                && (bytes[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }

        // PNG signature.
        byte[] pngSignature = {
                (byte) 0x89, 0x50, 0x4E, 0x47,
                0x0D, 0x0A, 0x1A, 0x0A
        };

        if (bytes.length >= pngSignature.length) {
            boolean matches = true;

            for (int i = 0; i < pngSignature.length; i++) {
                if (bytes[i] != pngSignature[i]) {
                    matches = false;
                    break;
                }
            }

            if (matches) {
                return "image/png";
            }
        }

        return null;
    }

    private String sha256(byte[] bytes) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(bytes));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(
                    "SHA-256 is unavailable",
                    exception
            );
        }
    }
}
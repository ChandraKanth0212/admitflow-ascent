package com.admitflow.application;

import com.admitflow.institution.Institution;
import jakarta.persistence.*;
import java.time.OffsetDateTime;

@Entity
@Table(name = "application_documents")
public class ApplicationDocument {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "institution_id", nullable = false)
    private Institution institution;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "application_id", nullable = false)
    private Application application;

    @Column(name = "document_type", nullable = false, length = 100)
    private String documentType;

    @Column(name = "original_filename", nullable = false, length = 255)
    private String originalFilename;

    @Column(name = "storage_key", nullable = false, unique = true, length = 100)
    private String storageKey;

    @Column(name = "content_type", nullable = false, length = 100)
    private String contentType;

    @Column(name = "file_size", nullable = false)
    private long fileSize;

    @Column(name = "sha256", nullable = false, length = 64)
    private String sha256;

    @Column(nullable = false, length = 20)
    private String status = "PENDING";

    @Column(name = "uploaded_at", nullable = false,
            insertable = false, updatable = false)
    private OffsetDateTime uploadedAt;

    @Column(name = "updated_at", nullable = false,
            insertable = false)
    private OffsetDateTime updatedAt;

    protected ApplicationDocument() {
    }

    public ApplicationDocument(
            Institution institution,
            Application application,
            String documentType,
            String originalFilename,
            String storageKey,
            String contentType,
            long fileSize,
            String sha256) {

        this.institution = institution;
        this.application = application;
        this.documentType = documentType;
        this.originalFilename = originalFilename;
        this.storageKey = storageKey;
        this.contentType = contentType;
        this.fileSize = fileSize;
        this.sha256 = sha256;
        this.status = "PENDING";
    }

    public Long getId() { return id; }
    public Institution getInstitution() { return institution; }
    public Application getApplication() { return application; }
    public String getDocumentType() { return documentType; }
    public String getOriginalFilename() { return originalFilename; }
    public String getStorageKey() { return storageKey; }
    public String getContentType() { return contentType; }
    public long getFileSize() { return fileSize; }
    public String getSha256() { return sha256; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public OffsetDateTime getUploadedAt() { return uploadedAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }
}
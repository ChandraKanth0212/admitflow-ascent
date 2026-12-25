-- Add the Admissions staff role without changing existing staff assignments.
INSERT INTO staff_roles (code, name, description)
VALUES (
    'ADMISSIONS',
    'Admissions',
    'Staff authorized to verify or reject application documents'
)
ON CONFLICT (code) DO NOTHING;


-- Support institution-scoped reviewer references.
ALTER TABLE staff_users
    ADD CONSTRAINT uq_staff_users_id_institution
    UNIQUE (id, institution_id);


-- Application records.
CREATE TABLE applications (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    institution_id BIGINT NOT NULL,
    course_id BIGINT NOT NULL,
    academic_session VARCHAR(20) NOT NULL,

    student_name VARCHAR(150) NOT NULL,
    student_phone VARCHAR(30) NOT NULL,
    normalized_student_phone VARCHAR(10) NOT NULL,
    parent_phone VARCHAR(30),
    student_email VARCHAR(255),

    application_status VARCHAR(30) NOT NULL DEFAULT 'SUBMITTED',

    access_token_hash VARCHAR(64) NOT NULL UNIQUE,

    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT ck_application_normalized_phone
        CHECK (normalized_student_phone ~ '^[0-9]{10}$'),

    CONSTRAINT uq_application_institution_session_phone
        UNIQUE (
            institution_id,
            academic_session,
            normalized_student_phone
        ),

    CONSTRAINT uq_applications_id_institution
        UNIQUE (id, institution_id),

    CONSTRAINT fk_application_course_tenant
        FOREIGN KEY (course_id, institution_id)
        REFERENCES courses (id, institution_id)
);

CREATE INDEX idx_applications_institution_created
    ON applications (institution_id, created_at);


-- Uploaded document metadata. Actual file bytes are stored outside PostgreSQL.
CREATE TABLE application_documents (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    institution_id BIGINT NOT NULL,
    application_id BIGINT NOT NULL,

    document_type VARCHAR(100) NOT NULL,
    original_filename VARCHAR(255) NOT NULL,
    storage_key VARCHAR(100) NOT NULL UNIQUE,
    content_type VARCHAR(100) NOT NULL,
    file_size BIGINT NOT NULL,
    sha256 VARCHAR(64) NOT NULL,

    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',

    uploaded_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT ck_document_status
        CHECK (status IN ('PENDING', 'VERIFIED', 'REJECTED')),

    CONSTRAINT ck_document_file_size
        CHECK (file_size BETWEEN 1 AND 10485760),

    CONSTRAINT ck_document_type_not_blank
        CHECK (LENGTH(BTRIM(document_type)) > 0),

    CONSTRAINT uq_application_documents_id_institution
        UNIQUE (id, institution_id),

    CONSTRAINT fk_document_application_tenant
        FOREIGN KEY (application_id, institution_id)
        REFERENCES applications (id, institution_id)
);

CREATE INDEX idx_documents_application
    ON application_documents (application_id, institution_id);


-- Append-only document review history.
CREATE TABLE document_reviews (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    institution_id BIGINT NOT NULL,
    document_id BIGINT NOT NULL,
    reviewer_staff_user_id BIGINT NOT NULL,

    decision VARCHAR(20) NOT NULL,
    reason VARCHAR(1000),

    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT ck_document_review_decision
        CHECK (decision IN ('VERIFIED', 'REJECTED')),

    CONSTRAINT ck_document_rejection_reason
        CHECK (
            decision <> 'REJECTED'
            OR (
                reason IS NOT NULL
                AND LENGTH(BTRIM(reason)) > 0
            )
        ),

    CONSTRAINT fk_review_document_tenant
        FOREIGN KEY (document_id, institution_id)
        REFERENCES application_documents (id, institution_id),

    CONSTRAINT fk_review_staff_tenant
        FOREIGN KEY (reviewer_staff_user_id, institution_id)
        REFERENCES staff_users (id, institution_id)
);

CREATE INDEX idx_document_reviews_document
    ON document_reviews (document_id, institution_id);


-- Prevent alteration or deletion of review history.
CREATE FUNCTION prevent_document_review_mutation()
RETURNS TRIGGER AS $$
BEGIN
    RAISE EXCEPTION 'Document review history is append-only';
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_document_reviews_append_only
BEFORE UPDATE OR DELETE ON document_reviews
FOR EACH ROW
EXECUTE FUNCTION prevent_document_review_mutation();
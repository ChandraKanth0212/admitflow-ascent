-- 1. Create controlled staff role catalogue.
CREATE TABLE staff_roles (
    code VARCHAR(30) PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    description VARCHAR(255),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Normalize existing role codes before applying the foreign key.
UPDATE staff_users
SET role = UPPER(BTRIM(role));

-- Reject invalid existing role values.
DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM staff_users
        WHERE role IS NULL OR BTRIM(role) = ''
    ) THEN
        RAISE EXCEPTION 'Existing staff account has an empty role';
    END IF;
END $$;

-- Seed the known Ascent staff roles.
INSERT INTO staff_roles (code, name, description)
VALUES
    ('ADMIN', 'Administrator', 'Institution and system configuration'),
    ('COUNSELLOR', 'Counsellor', 'Enquiries and admissions'),
    ('ACADEMIC', 'Academic', 'Academic assessment and batch operations'),
    ('ACCOUNTS', 'Accounts', 'Fees, receipts and refunds'),
    ('DIRECTOR', 'Director', 'Approvals and oversight')
ON CONFLICT (code) DO NOTHING;

-- Preserve additional existing role codes.
INSERT INTO staff_roles (code, name, description)
SELECT DISTINCT
    role,
    INITCAP(REPLACE(LOWER(role), '_', ' ')),
    'Preserved from existing staff account data'
FROM staff_users
ON CONFLICT (code) DO NOTHING;

ALTER TABLE staff_users
    ADD CONSTRAINT fk_staff_users_role
    FOREIGN KEY (role) REFERENCES staff_roles(code);

CREATE INDEX idx_staff_users_role
    ON staff_users(role);


-- 2. Support institution-safe course references.
ALTER TABLE courses
    ADD CONSTRAINT uq_courses_id_institution
    UNIQUE (id, institution_id);


-- 3. Create institution- and course-specific batches.
CREATE TABLE batches (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    institution_id BIGINT NOT NULL,
    course_id BIGINT NOT NULL,
    academic_session VARCHAR(20) NOT NULL,
    code VARCHAR(50) NOT NULL,
    name VARCHAR(100) NOT NULL,
    batch_type VARCHAR(20) NOT NULL,
    capacity INTEGER NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT ck_batch_type
        CHECK (batch_type IN ('STAR', 'REGULAR')),

    CONSTRAINT ck_batch_capacity
        CHECK (
            (batch_type = 'STAR' AND capacity BETWEEN 1 AND 60)
            OR
            (batch_type = 'REGULAR' AND capacity BETWEEN 1 AND 120)
        ),

    CONSTRAINT uq_batch_institution_course_session_code
        UNIQUE (institution_id, course_id, academic_session, code),

    CONSTRAINT fk_batch_course_tenant
        FOREIGN KEY (course_id, institution_id)
        REFERENCES courses (id, institution_id)
);

CREATE INDEX idx_batches_institution_course_session
    ON batches (institution_id, course_id, academic_session);
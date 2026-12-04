CREATE TABLE institutions (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id             UUID         NOT NULL UNIQUE REFERENCES users(id),
    name                VARCHAR(255) NOT NULL,
    description         TEXT,
    website             VARCHAR(500),
    invite_code         VARCHAR(20)  NOT NULL UNIQUE,
    version             BIGINT       NOT NULL DEFAULT 0,
    create_by           VARCHAR(255) NOT NULL,
    created_date        TIMESTAMP(6) NOT NULL,
    last_modified_by    VARCHAR(255),
    last_modified_date  TIMESTAMP(6),
    status              VARCHAR(255) NOT NULL
);

ALTER TABLE student_profiles ADD COLUMN institution_id UUID REFERENCES institutions(id);
CREATE INDEX idx_student_profiles_institution_id ON student_profiles (institution_id);

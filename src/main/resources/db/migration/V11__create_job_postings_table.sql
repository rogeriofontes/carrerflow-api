CREATE TABLE job_postings (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id          UUID            NOT NULL REFERENCES companies (id),
    title               VARCHAR(180)    NOT NULL,
    description         TEXT            NOT NULL,
    location            VARCHAR(180),
    work_mode           VARCHAR(30)     NOT NULL,
    employment_type     VARCHAR(30)     NOT NULL,
    salary_min          NUMERIC(12, 2),
    salary_max          NUMERIC(12, 2),
    active              BOOLEAN         NOT NULL DEFAULT true,
    create_by           VARCHAR(255)    NOT NULL,
    created_date        TIMESTAMP(6)    NOT NULL,
    last_modified_by    VARCHAR(255),
    last_modified_date  TIMESTAMP(6),
    status              VARCHAR(255)    NOT NULL
);

CREATE TABLE job_posting_skills (
    job_posting_id UUID         NOT NULL REFERENCES job_postings (id) ON DELETE CASCADE,
    skill          VARCHAR(255) NOT NULL
);

CREATE INDEX idx_job_postings_company ON job_postings (company_id);
CREATE INDEX idx_job_postings_active ON job_postings (active);
CREATE INDEX idx_job_posting_skills_skill ON job_posting_skills (skill);

ALTER TABLE job_applications ADD COLUMN job_posting_id UUID REFERENCES job_postings (id);
CREATE INDEX idx_job_applications_job_posting ON job_applications (job_posting_id);

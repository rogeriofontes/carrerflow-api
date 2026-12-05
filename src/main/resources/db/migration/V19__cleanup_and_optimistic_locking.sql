-- Generic "status" column of BaseEntity was never read; domain-specific status columns remain.
ALTER TABLE users DROP COLUMN IF EXISTS status;
ALTER TABLE student_profiles DROP COLUMN IF EXISTS status;
ALTER TABLE companies DROP COLUMN IF EXISTS status;
ALTER TABLE job_applications DROP COLUMN IF EXISTS status;
ALTER TABLE interviews DROP COLUMN IF EXISTS status;
ALTER TABLE resumes DROP COLUMN IF EXISTS status;
ALTER TABLE challenges DROP COLUMN IF EXISTS status;
ALTER TABLE submissions DROP COLUMN IF EXISTS status;
ALTER TABLE star_evaluations DROP COLUMN IF EXISTS status;
ALTER TABLE job_postings DROP COLUMN IF EXISTS status;
ALTER TABLE institutions DROP COLUMN IF EXISTS status;
ALTER TABLE notifications DROP COLUMN IF EXISTS status;
ALTER TABLE password_reset_tokens DROP COLUMN IF EXISTS status;

CREATE INDEX idx_job_applications_application_status ON job_applications (application_status);

-- One company profile per user (already enforced by CompanyService since the role rework).
DROP INDEX IF EXISTS idx_companies_user_id;
CREATE UNIQUE INDEX ux_companies_user_id ON companies (user_id);

-- Optimistic locking.
ALTER TABLE users ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE submissions ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE student_profiles ADD COLUMN version BIGINT NOT NULL DEFAULT 0;

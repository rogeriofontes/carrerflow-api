ALTER TABLE challenges ADD COLUMN deadline TIMESTAMP;
ALTER TABLE challenges ADD COLUMN rubric TEXT;

CREATE TABLE job_posting_challenges (
    job_posting_id UUID NOT NULL REFERENCES job_postings (id) ON DELETE CASCADE,
    challenge_id   UUID NOT NULL REFERENCES challenges (id) ON DELETE CASCADE,
    PRIMARY KEY (job_posting_id, challenge_id)
);

CREATE INDEX idx_job_posting_challenges_challenge_id ON job_posting_challenges (challenge_id);

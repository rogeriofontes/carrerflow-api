CREATE UNIQUE INDEX ux_job_applications_user_posting
    ON job_applications (user_id, job_posting_id)
    WHERE job_posting_id IS NOT NULL;

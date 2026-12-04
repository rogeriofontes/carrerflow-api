-- Keep the oldest application per applicant/posting linked; older duplicates (possible before this rule)
-- become manual applications so no data is lost and the unique index can be created.
UPDATE job_applications ja
SET job_posting_id = NULL
WHERE ja.job_posting_id IS NOT NULL
  AND EXISTS (SELECT 1
              FROM job_applications o
              WHERE o.user_id = ja.user_id
                AND o.job_posting_id = ja.job_posting_id
                AND (o.created_date < ja.created_date OR (o.created_date = ja.created_date AND o.id < ja.id)));

CREATE UNIQUE INDEX ux_job_applications_user_posting
    ON job_applications (user_id, job_posting_id)
    WHERE job_posting_id IS NOT NULL;

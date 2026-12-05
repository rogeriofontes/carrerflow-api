ALTER TABLE users ADD COLUMN terms_accepted_version VARCHAR(20);
ALTER TABLE users ADD COLUMN terms_accepted_at TIMESTAMP(6);
ALTER TABLE users ADD COLUMN deleted_at TIMESTAMP(6);
-- User the notification talks about (e.g. the applicant), so erasure redacts only that person.
ALTER TABLE notifications ADD COLUMN subject_user_id UUID;
-- Backfill notifications created before this migration from the message patterns used for applications.
UPDATE notifications n
SET subject_user_id = (
    SELECT a.user_id
    FROM job_applications a
    JOIN companies c ON c.id = a.company_id
    JOIN users u ON u.id = a.user_id
    WHERE c.user_id = n.user_id
      AND (n.message LIKE u.name || ' se candidatou para %'
           OR n.message LIKE 'A candidatura de ' || u.name || ' para %')
    LIMIT 1)
WHERE n.subject_user_id IS NULL
  AND n.type IN ('APPLICATION_RECEIVED', 'APPLICATION_STATUS_CHANGED');

ALTER TABLE users ADD COLUMN terms_accepted_version VARCHAR(20);
ALTER TABLE users ADD COLUMN terms_accepted_at TIMESTAMP(6);
ALTER TABLE users ADD COLUMN deleted_at TIMESTAMP(6);
-- User the notification talks about (e.g. the applicant), so erasure redacts only that person.
ALTER TABLE notifications ADD COLUMN subject_user_id UUID;

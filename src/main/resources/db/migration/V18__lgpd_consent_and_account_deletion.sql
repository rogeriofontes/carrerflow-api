ALTER TABLE users ADD COLUMN terms_accepted_version VARCHAR(20);
ALTER TABLE users ADD COLUMN terms_accepted_at TIMESTAMP(6);
ALTER TABLE users ADD COLUMN deleted_at TIMESTAMP(6);

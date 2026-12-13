-- The language reported by the member. A member who has never reported one receives French mail.
BEGIN;

SET LOCAL lock_timeout = '10s';

ALTER TABLE users ADD COLUMN IF NOT EXISTS language VARCHAR(16)
    CONSTRAINT users_language_check CHECK (language ~ '^[a-z]{2,3}(-[A-Za-z0-9]{2,8})*$');

COMMIT;

-- The moment from which the tokens of an account are accepted (#121). A token was valid as long as its signature and
-- expiry were: a password change signed no device out, and the token of a deleted account opened whatever account later
-- took its address. The API refuses a token issued before sessions_valid_from, sets it when an account is created and
-- when its password changes, and refuses the token of an address that no account holds.
--
-- The accounts that exist get the epoch, so that the tokens in use stay valid and the deployment signs nobody out.
-- created_at is not used for them: it is a TIMESTAMP without time zone, and reading it as an instant depends on the
-- time zone of whoever wrote it. The default is a constant, so the column is added without rewriting the table, and a
-- second run finds it and changes nothing.
--
-- Run it before deploying the API that reads the column.
BEGIN;
SET LOCAL lock_timeout = '10s';

ALTER TABLE users ADD COLUMN IF NOT EXISTS sessions_valid_from TIMESTAMPTZ NOT NULL DEFAULT 'epoch';

COMMIT;

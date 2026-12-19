BEGIN;
SET LOCAL lock_timeout = '10s';

-- Keep the result id after removal so a retry never writes a deleted message again.
CREATE TABLE IF NOT EXISTS creation_receipt (
    author_id bigint NOT NULL REFERENCES users ON DELETE CASCADE,
    operation varchar(32) NOT NULL,
    request_key varchar(128) NOT NULL,
    fingerprint varchar(64) NOT NULL,
    result_id bigint NOT NULL,
    PRIMARY KEY (author_id, operation, request_key)
);

COMMIT;

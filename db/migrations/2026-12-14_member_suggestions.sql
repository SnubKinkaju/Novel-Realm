-- The readers a member asked not to be suggested again; removing the row undoes it.
BEGIN;

CREATE TABLE IF NOT EXISTS social_suggestion_dismissal (
    user_id bigint NOT NULL REFERENCES users ON DELETE CASCADE,
    member_id bigint NOT NULL REFERENCES users ON DELETE CASCADE,
    dismissed_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    CHECK (user_id <> member_id),
    PRIMARY KEY (user_id, member_id)
);

COMMIT;

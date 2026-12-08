-- PostgreSQL 16 treats the NULL novel as one account-wide scope. Each value
-- inherits independently. With no stored choices the server supplies its defaults.
BEGIN;
SET LOCAL lock_timeout = '10s';

CREATE TABLE IF NOT EXISTS chapter_list_view (
    user_id bigint NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    novel_id bigint REFERENCES novels(id) ON DELETE CASCADE,
    read_filter varchar(16) CHECK (read_filter IN ('ALL', 'UNREAD', 'IN_PROGRESS', 'READ')),
    bookmarked_only boolean,
    sort_by varchar(12) CHECK (sort_by IN ('NUMBER', 'TITLE', 'ADDED_AT')),
    sort_direction varchar(4) CHECK (sort_direction IN ('ASC', 'DESC')),
    display_mode varchar(20) CHECK (display_mode IN ('TITLE_AND_NUMBER', 'NUMBER_ONLY')),
    CONSTRAINT chapter_list_view_scope_uq UNIQUE NULLS NOT DISTINCT (user_id, novel_id),
    CONSTRAINT chapter_list_view_nonempty_ck CHECK (
        num_nonnulls(read_filter, bookmarked_only, sort_by, sort_direction, display_mode) > 0
    )
);
COMMIT;

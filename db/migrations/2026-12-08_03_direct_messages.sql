BEGIN;

CREATE TABLE IF NOT EXISTS dm_settings (
    user_id bigint PRIMARY KEY REFERENCES users ON DELETE CASCADE,
    audience varchar(12) CHECK (audience IN ('EVERYONE', 'FOLLOWING', 'NOBODY')),
    read_receipts boolean NOT NULL DEFAULT true,
    push_previews boolean NOT NULL DEFAULT true
);

CREATE TABLE IF NOT EXISTS dm_conversation (
    id bigserial PRIMARY KEY,
    kind varchar(8) NOT NULL DEFAULT 'DIRECT' CHECK (kind IN ('DIRECT', 'GROUP')),
    direct_low bigint REFERENCES users ON DELETE CASCADE,
    direct_high bigint REFERENCES users ON DELETE CASCADE,
    first_sender bigint REFERENCES users ON DELETE CASCADE,
    started_at timestamptz,
    stranger boolean NOT NULL DEFAULT false,
    CHECK ((kind = 'DIRECT' AND direct_low IS NOT NULL AND direct_high IS NOT NULL AND direct_low < direct_high)
        OR (kind = 'GROUP' AND direct_low IS NULL AND direct_high IS NULL)),
    CHECK ((first_sender IS NULL) = (started_at IS NULL)),
    UNIQUE (direct_low, direct_high)
);
CREATE INDEX IF NOT EXISTS dm_stranger_starts ON dm_conversation (first_sender, started_at) WHERE stranger;

CREATE TABLE IF NOT EXISTS dm_member (
    conversation_id bigint NOT NULL REFERENCES dm_conversation ON DELETE CASCADE,
    user_id bigint NOT NULL REFERENCES users ON DELETE CASCADE,
    role varchar(8) NOT NULL DEFAULT 'MEMBER' CHECK (role IN ('OWNER', 'MEMBER')),
    state varchar(8) NOT NULL DEFAULT 'ACTIVE' CHECK (state IN ('ACTIVE', 'REQUEST', 'DECLINED')),
    muted boolean NOT NULL DEFAULT false,
    pinned boolean NOT NULL DEFAULT false,
    archived boolean NOT NULL DEFAULT false,
    read_id bigint NOT NULL DEFAULT 0,
    delivered_id bigint NOT NULL DEFAULT 0,
    seen_id bigint NOT NULL DEFAULT 0,
    PRIMARY KEY (conversation_id, user_id)
);
CREATE INDEX IF NOT EXISTS dm_member_inbox ON dm_member (user_id, state, archived, pinned, conversation_id);

CREATE TABLE IF NOT EXISTS dm_message (
    id bigserial PRIMARY KEY,
    conversation_id bigint NOT NULL,
    sender_id bigint NOT NULL,
    client_id uuid NOT NULL,
    fingerprint char(64) NOT NULL,
    kind varchar(8) NOT NULL CHECK (kind IN ('TEXT', 'GIF', 'NOVEL', 'CHAPTER', 'QUOTE')),
    body varchar(2000),
    gif_url varchar(2048),
    novel_id bigint,
    chapter_id bigint,
    quote_id bigint,
    block_index integer,
    novel_title text,
    chapter_number integer,
    cover_url text,
    quote_text text,
    reply_to_id bigint,
    created_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    edited_at timestamptz,
    removed_at timestamptz,
    UNIQUE (sender_id, client_id),
    UNIQUE (conversation_id, id),
    FOREIGN KEY (conversation_id, sender_id) REFERENCES dm_member ON DELETE CASCADE,
    FOREIGN KEY (conversation_id, reply_to_id) REFERENCES dm_message (conversation_id, id) ON DELETE CASCADE,
    CHECK (removed_at IS NOT NULL OR CASE kind
        WHEN 'TEXT' THEN body IS NOT NULL AND length(body) BETWEEN 1 AND 2000
        WHEN 'GIF' THEN gif_url IS NOT NULL
        WHEN 'NOVEL' THEN novel_id IS NOT NULL
        WHEN 'CHAPTER' THEN novel_id IS NOT NULL AND chapter_id IS NOT NULL
        WHEN 'QUOTE' THEN novel_id IS NOT NULL AND chapter_id IS NOT NULL AND quote_id IS NOT NULL AND quote_text IS NOT NULL END)
);

CREATE TABLE IF NOT EXISTS dm_hidden (
    message_id bigint NOT NULL REFERENCES dm_message ON DELETE CASCADE,
    user_id bigint NOT NULL REFERENCES users ON DELETE CASCADE,
    PRIMARY KEY (message_id, user_id)
);

CREATE TABLE IF NOT EXISTS dm_reaction (
    message_id bigint NOT NULL REFERENCES dm_message ON DELETE CASCADE,
    user_id bigint NOT NULL REFERENCES users ON DELETE CASCADE,
    emoji text NOT NULL,
    PRIMARY KEY (message_id, user_id)
);

CREATE TABLE IF NOT EXISTS dm_mention (
    message_id bigint NOT NULL REFERENCES dm_message ON DELETE CASCADE,
    user_id bigint NOT NULL REFERENCES users ON DELETE CASCADE,
    PRIMARY KEY (message_id, user_id)
);

CREATE TABLE IF NOT EXISTS dm_report (
    id bigserial PRIMARY KEY,
    reporter_id bigint NOT NULL REFERENCES users ON DELETE CASCADE,
    conversation_id bigint NOT NULL REFERENCES dm_conversation ON DELETE CASCADE,
    message_id bigint,
    reason varchar(1000) NOT NULL CHECK (length(trim(reason)) > 0),
    created_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    reviewed_at timestamptz,
    FOREIGN KEY (conversation_id, message_id) REFERENCES dm_message (conversation_id, id) ON DELETE CASCADE,
    UNIQUE NULLS NOT DISTINCT (reporter_id, conversation_id, message_id)
);

COMMIT;

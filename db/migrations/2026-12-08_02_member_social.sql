-- Social preferences are opt-in. An absent row means a public identity and a private library.
BEGIN;

CREATE TABLE IF NOT EXISTS social_preference (
    user_id bigint PRIMARY KEY REFERENCES users ON DELETE CASCADE,
    private_profile boolean NOT NULL DEFAULT false,
    share_library boolean NOT NULL DEFAULT false
);

CREATE TABLE IF NOT EXISTS social_shared_shelf (
    user_id bigint NOT NULL,
    shelf_id bigint NOT NULL,
    PRIMARY KEY (user_id, shelf_id),
    FOREIGN KEY (user_id, shelf_id) REFERENCES categories (user_id, id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS social_showcase (
    user_id bigint NOT NULL REFERENCES users ON DELETE CASCADE,
    position smallint NOT NULL CHECK (position BETWEEN 1 AND 3),
    novel_id bigint NOT NULL REFERENCES novels ON DELETE CASCADE,
    PRIMARY KEY (user_id, position),
    UNIQUE (user_id, novel_id)
);

CREATE TABLE IF NOT EXISTS social_follow (
    id bigserial PRIMARY KEY,
    follower_id bigint NOT NULL REFERENCES users ON DELETE CASCADE,
    followed_id bigint NOT NULL REFERENCES users ON DELETE CASCADE,
    status varchar(12) NOT NULL CHECK (status IN ('REQUESTED', 'FOLLOWING')),
    CHECK (follower_id <> followed_id),
    UNIQUE (follower_id, followed_id)
);
CREATE INDEX IF NOT EXISTS social_follow_incoming ON social_follow (followed_id, status, id DESC);
CREATE INDEX IF NOT EXISTS social_follow_outgoing ON social_follow (follower_id, status, id DESC);

CREATE TABLE IF NOT EXISTS social_restriction (
    owner_id bigint NOT NULL REFERENCES users ON DELETE CASCADE,
    member_id bigint NOT NULL REFERENCES users ON DELETE CASCADE,
    kind varchar(5) NOT NULL CHECK (kind IN ('BLOCK', 'MUTE')),
    CHECK (owner_id <> member_id),
    PRIMARY KEY (owner_id, member_id, kind)
);

CREATE TABLE IF NOT EXISTS social_post (
    id bigserial PRIMARY KEY,
    author_id bigint NOT NULL REFERENCES users ON DELETE CASCADE,
    kind varchar(16) NOT NULL CHECK (kind IN ('REVIEW', 'QUOTE', 'READING_RECAP')),
    novel_id bigint NOT NULL REFERENCES novels ON DELETE CASCADE,
    chapter_id bigint REFERENCES chapters ON DELETE CASCADE,
    quote_id bigint REFERENCES passage_annotation ON DELETE CASCADE,
    review_id bigint REFERENCES review ON DELETE CASCADE,
    body text,
    rating smallint CHECK (rating BETWEEN 1 AND 5),
    published_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    CHECK ((kind = 'QUOTE' AND quote_id IS NOT NULL AND chapter_id IS NOT NULL AND review_id IS NULL)
        OR (kind = 'REVIEW' AND review_id IS NOT NULL AND quote_id IS NULL AND rating IS NOT NULL)
        OR (kind = 'READING_RECAP' AND quote_id IS NULL AND review_id IS NULL AND body IS NOT NULL))
);
CREATE INDEX IF NOT EXISTS social_post_feed ON social_post (published_at DESC, id DESC);
CREATE INDEX IF NOT EXISTS social_post_author ON social_post (author_id, published_at DESC, id DESC);

-- Retain the key after withdrawal so an offline retry cannot publish the text again.
CREATE TABLE IF NOT EXISTS social_post_receipt (
    author_id bigint NOT NULL REFERENCES users ON DELETE CASCADE,
    request_key varchar(128) NOT NULL,
    fingerprint varchar(64) NOT NULL,
    post_id bigint REFERENCES social_post ON DELETE SET NULL,
    PRIMARY KEY (author_id, request_key)
);
CREATE INDEX IF NOT EXISTS social_post_receipt_post ON social_post_receipt (post_id);

CREATE TABLE IF NOT EXISTS social_reaction (
    post_id bigint NOT NULL REFERENCES social_post ON DELETE CASCADE,
    user_id bigint NOT NULL REFERENCES users ON DELETE CASCADE,
    PRIMARY KEY (post_id, user_id)
);

CREATE TABLE IF NOT EXISTS social_reply (
    id bigserial PRIMARY KEY,
    post_id bigint NOT NULL REFERENCES social_post ON DELETE CASCADE,
    author_id bigint NOT NULL REFERENCES users ON DELETE CASCADE,
    body varchar(2000) NOT NULL,
    published_at timestamptz NOT NULL DEFAULT clock_timestamp()
);
CREATE INDEX IF NOT EXISTS social_reply_thread ON social_reply (post_id, id);

CREATE TABLE IF NOT EXISTS social_report (
    id bigserial PRIMARY KEY,
    reporter_id bigint NOT NULL REFERENCES users ON DELETE CASCADE,
    member_id bigint NOT NULL REFERENCES users ON DELETE CASCADE,
    kind varchar(6) NOT NULL CHECK (kind IN ('MEMBER', 'POST')),
    post_id bigint REFERENCES social_post ON DELETE SET NULL,
    reason varchar(1000) NOT NULL,
    created_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    reviewed_at timestamptz,
    CHECK (reporter_id <> member_id AND (kind = 'POST' OR post_id IS NULL))
);
CREATE UNIQUE INDEX IF NOT EXISTS social_report_member ON social_report (reporter_id, member_id) WHERE kind = 'MEMBER';
CREATE UNIQUE INDEX IF NOT EXISTS social_report_post ON social_report (reporter_id, post_id) WHERE kind = 'POST';

CREATE TABLE IF NOT EXISTS social_notice (
    id bigserial PRIMARY KEY,
    seq bigint NOT NULL DEFAULT nextval('notification_seq'),
    follow_id bigint NOT NULL REFERENCES social_follow ON DELETE CASCADE,
    user_id bigint NOT NULL REFERENCES users ON DELETE CASCADE,
    actor_id bigint NOT NULL REFERENCES users ON DELETE CASCADE,
    kind varchar(24) NOT NULL CHECK (kind IN ('NEW_FOLLOWER', 'FOLLOW_REQUEST', 'FOLLOW_REQUEST_ACCEPTED')),
    is_read boolean NOT NULL DEFAULT false,
    created_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    UNIQUE (follow_id, kind)
);
CREATE INDEX IF NOT EXISTS social_notice_bell ON social_notice (user_id, seq DESC);

-- The old directory and the social projections consult the same live policy before paging.
CREATE OR REPLACE FUNCTION social_blocked(viewer bigint, member bigint) RETURNS boolean
LANGUAGE sql STABLE AS $$
    SELECT EXISTS (SELECT 1 FROM social_restriction WHERE kind = 'BLOCK'
        AND ((owner_id = viewer AND member_id = member) OR (owner_id = member AND member_id = viewer)))
$$;

CREATE OR REPLACE FUNCTION social_hidden(viewer bigint, member bigint) RETURNS boolean
LANGUAGE sql STABLE AS $$
    SELECT social_blocked(viewer, member)
        OR EXISTS (SELECT 1 FROM social_restriction WHERE owner_id = viewer AND member_id = member AND kind = 'MUTE')
        OR EXISTS (SELECT 1 FROM social_report WHERE reporter_id = viewer AND member_id = member AND kind = 'MEMBER')
$$;

CREATE OR REPLACE FUNCTION social_can_read(viewer bigint, member bigint) RETURNS boolean
LANGUAGE sql STABLE AS $$
    SELECT viewer = member OR (NOT social_hidden(viewer, member) AND (
        NOT EXISTS (SELECT 1 FROM social_preference WHERE user_id = member AND private_profile)
        OR EXISTS (SELECT 1 FROM social_follow WHERE follower_id = viewer AND followed_id = member AND status = 'FOLLOWING')
    ))
$$;

COMMIT;

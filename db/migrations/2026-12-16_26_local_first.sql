-- The local-first rebuild: the server keeps the copy of the members' reading their devices sync, and holds no chapter
-- text any more. The whole history of the schema before it is in db/init/01_init.sql; this file brings a database in
-- service from that history to the same place, and plays again without changing anything.
--
-- First the tables of the sync (module sync). Every member_* row is named by natural keys, the family key of its
-- source and its address, a category's uuid, a preference's key, so that nothing the catalogue does removes or rewrites
-- it; edition_id and chapter_id only cache the catalogue's row at that address.
--
-- Then the schema that every run sets again and a second run finds set: one member's report is enough for a chapter
-- (D14 A), whose member is kept in chapters.reported_by for an administrator; no account deletion and no delete of the
-- catalogue may cascade into what other members wrote, so every foreign key of the community and of the catalogue to
-- novels, chapters and novel_editions becomes ON DELETE RESTRICT; the spoiler gate reads the chapters a viewer read in
-- member_chapter, by the id the sync caches; member_category gains the pair of its member and its id, which
-- social_shared_shelf names; the members' novels the catalogue lacks are indexed by their address, which a report
-- creating their edition links.
--
-- Then the data, while the old tables exist: the legacy works became Chikari editions in production on 2026-12-15, so
-- step 1 only asserts it and gives the remaining Chikari chapters their address; step 2 renames or folds the editions
-- stored under a language variant of a site into its family; steps 3 to 6 copy the library, the categories, the marks,
-- the history and the preferences, each row once, keyed by its natural key; step 7 points the shared shelves at the
-- copied categories; step 8 removes the NEW_CHAPTER notifications; each copied row takes the next seq of its member
-- (step 9); step 10 compares, per member, what the old tables hold with what was copied, and per table the rows of the
-- community before and after, and counts the rows that name a work or a chapter that does not exist; step 11 drops the
-- old tables and columns, the text of the chapters among them, once every annotation holds its neighbours and every
-- chapter its address. A difference raises an exception, which rolls everything back. What cannot be carried (a mark on
-- a chapter without an address, say) is listed by a notice for a hand fix.
--
-- Last, the read of an edition past a chapter id walks an index of the edition and the id, built concurrently since
-- chapters keeps serving, as is the index the deletion of a member reads to clear reported_by; the concurrent builds run
-- outside a transaction, under the lock_timeout this file sets for its session.
BEGIN;

SET LOCAL lock_timeout = '10s';

-- The sync of a member's reading between their devices (module sync). Every member_* row is named by natural keys,
-- the family key of its source and its address, a category's uuid, a preference's key, so that nothing the catalogue
-- does removes or rewrites it; edition_id and chapter_id only cache the catalogue's row at that address. Each value
-- group carries the stamp of its last change (*_changed_at, a hybrid logical clock in epoch milliseconds, 0 = never
-- set), which the latest change wins by, and the device whose change of it won last (*_changed_by), which an equal
-- stamp falls to; a row of one group keeps it in changed_by. seq numbers the rows a member's syncs changed, one after
-- the other, so that a device pulls what changed after the last seq it saw; member_sync_state holds the last one, and
-- its row lock serialises the syncs of one member.
CREATE TABLE IF NOT EXISTS member_sync_state (
    user_id  bigint PRIMARY KEY REFERENCES users ON DELETE CASCADE,
    last_seq bigint NOT NULL DEFAULT 0
);

-- The batches applied in the last 14 days, so that a batch sent again after its answer was lost applies once, and
-- the last one each device saw acknowledged: a device that names a batch the server no longer knows was restored
-- from a backup and starts over.
CREATE TABLE IF NOT EXISTS sync_batch (
    user_id    bigint NOT NULL REFERENCES users ON DELETE CASCADE,
    batch_id   uuid   NOT NULL,
    device_id  uuid   NOT NULL,
    applied_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, batch_id)
);

CREATE INDEX IF NOT EXISTS sync_batch_applied ON sync_batch (applied_at);

CREATE TABLE IF NOT EXISTS sync_device (
    user_id       bigint NOT NULL REFERENCES users ON DELETE CASCADE,
    device_id     uuid   NOT NULL,
    last_batch_id uuid   NOT NULL,
    last_seen_at  timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, device_id)
);

-- The novels of a member, with the snapshot a shelf shows before the catalogue knows them.
CREATE TABLE IF NOT EXISTS member_novel (
    id                       bigserial PRIMARY KEY,
    user_id                  bigint NOT NULL REFERENCES users ON DELETE CASCADE,
    source                   varchar(32)  NOT NULL,
    address                  varchar(512) NOT NULL,
    title                    varchar(255) NOT NULL,
    author                   varchar(255),
    cover_url                varchar(500),
    status                   smallint,
    favorite_at              timestamptz,
    favorite_changed_at      bigint NOT NULL DEFAULT 0,
    notes                    text NOT NULL DEFAULT '',
    notes_changed_at         bigint NOT NULL DEFAULT 0,
    chapter_flags            bigint NOT NULL DEFAULT 0,
    chapter_flags_changed_at bigint NOT NULL DEFAULT 0,
    moved_to_source          varchar(32),
    moved_to_address         varchar(512),
    moved_changed_at         bigint NOT NULL DEFAULT 0,
    custom_cover             char(64),
    custom_cover_changed_at  bigint NOT NULL DEFAULT 0,
    edition_id               bigint REFERENCES novel_editions ON DELETE SET NULL,
    favorite_changed_by      uuid,
    notes_changed_by         uuid,
    chapter_flags_changed_by uuid,
    moved_changed_by         uuid,
    custom_cover_changed_by  uuid,
    seq                      bigint NOT NULL,
    CONSTRAINT member_novel_address_uq UNIQUE (user_id, source, address)
);

CREATE INDEX IF NOT EXISTS member_novel_seq ON member_novel (user_id, seq);
CREATE INDEX IF NOT EXISTS member_novel_edition_in_library ON member_novel (edition_id) WHERE favorite_at IS NOT NULL;
CREATE INDEX IF NOT EXISTS member_novel_edition ON member_novel (edition_id, user_id);
CREATE INDEX IF NOT EXISTS member_novel_custom_cover ON member_novel (user_id, custom_cover)
    WHERE custom_cover IS NOT NULL;

-- The chapters of a member's novels they marked, positioned, read or finished; read_duration_ms adds the reading
-- time of every device.
CREATE TABLE IF NOT EXISTS member_chapter (
    id                   bigserial PRIMARY KEY,
    member_novel_id      bigint NOT NULL REFERENCES member_novel ON DELETE CASCADE,
    user_id              bigint NOT NULL,
    address              varchar(512) NOT NULL,
    name                 varchar(255) NOT NULL,
    number               real NOT NULL,
    read                 boolean NOT NULL DEFAULT false,
    read_changed_at      bigint NOT NULL DEFAULT 0,
    bookmark             boolean NOT NULL DEFAULT false,
    bookmark_changed_at  bigint NOT NULL DEFAULT 0,
    finished_at          timestamptz,
    finished_changed_at  bigint NOT NULL DEFAULT 0,
    block                int NOT NULL DEFAULT 0,
    block_offset         int NOT NULL DEFAULT 0,
    position_changed_at  bigint NOT NULL DEFAULT 0,
    last_read_at         timestamptz,
    last_read_changed_at bigint NOT NULL DEFAULT 0,
    read_duration_ms     bigint NOT NULL DEFAULT 0,
    chapter_id           bigint REFERENCES chapters ON DELETE SET NULL,
    read_changed_by      uuid,
    bookmark_changed_by  uuid,
    finished_changed_by  uuid,
    position_changed_by  uuid,
    last_read_changed_by uuid,
    seq                  bigint NOT NULL,
    CONSTRAINT member_chapter_address_uq UNIQUE (member_novel_id, address)
);

CREATE INDEX IF NOT EXISTS member_chapter_seq ON member_chapter (user_id, seq);
CREATE INDEX IF NOT EXISTS member_chapter_read ON member_chapter (user_id, chapter_id) WHERE read;
CREATE INDEX IF NOT EXISTS member_chapter_chapter ON member_chapter (chapter_id) WHERE chapter_id IS NOT NULL;
CREATE INDEX IF NOT EXISTS member_chapter_finished ON member_chapter (user_id, finished_at DESC)
    WHERE finished_at IS NOT NULL;

-- The categories of a member. A deletion is final; merged_into names the category of the same name it was merged
-- into, and a category a membership named before its own row arrived waits with an empty name, stamped 0.
CREATE TABLE IF NOT EXISTS member_category (
    id                  bigserial PRIMARY KEY,
    user_id             bigint NOT NULL REFERENCES users ON DELETE CASCADE,
    uuid                uuid NOT NULL,
    name                varchar(100) NOT NULL,
    name_changed_at     bigint NOT NULL DEFAULT 0,
    position            int NOT NULL,
    position_changed_at bigint NOT NULL DEFAULT 0,
    flags               bigint NOT NULL DEFAULT 0,
    flags_changed_at    bigint NOT NULL DEFAULT 0,
    deleted_at          bigint,
    merged_into         uuid,
    name_changed_by     uuid,
    position_changed_by uuid,
    flags_changed_by    uuid,
    seq                 bigint NOT NULL,
    CONSTRAINT member_category_uuid_uq UNIQUE (user_id, uuid)
);

CREATE INDEX IF NOT EXISTS member_category_seq ON member_category (user_id, seq);

-- Whether a novel is filed under a category; a removal stays as member = false, so that it reaches every device.
CREATE TABLE IF NOT EXISTS member_novel_category (
    member_novel_id bigint NOT NULL REFERENCES member_novel ON DELETE CASCADE,
    category_id     bigint NOT NULL REFERENCES member_category ON DELETE CASCADE,
    user_id         bigint NOT NULL,
    member          boolean NOT NULL,
    changed_at      bigint NOT NULL,
    changed_by      uuid,
    seq             bigint NOT NULL,
    PRIMARY KEY (member_novel_id, category_id)
);

CREATE INDEX IF NOT EXISTS member_novel_category_seq ON member_novel_category (user_id, seq);
CREATE INDEX IF NOT EXISTS member_novel_category_category ON member_novel_category (category_id);

-- The clears of a member's history: every reading stamped before at is cleared, those a device sends late included.
-- An empty source and address clear the whole history.
CREATE TABLE IF NOT EXISTS member_history_clear (
    user_id bigint NOT NULL REFERENCES users ON DELETE CASCADE,
    source  varchar(32)  NOT NULL DEFAULT '',
    address varchar(512) NOT NULL DEFAULT '',
    at      bigint NOT NULL,
    seq     bigint NOT NULL,
    PRIMARY KEY (user_id, source, address)
);

CREATE INDEX IF NOT EXISTS member_history_clear_seq ON member_history_clear (user_id, seq);

-- The settings that follow a member between their devices.
CREATE TABLE IF NOT EXISTS member_preference (
    user_id    bigint NOT NULL REFERENCES users ON DELETE CASCADE,
    key        varchar(40) NOT NULL,
    value      jsonb NOT NULL,
    changed_at bigint NOT NULL,
    changed_by uuid,
    seq        bigint NOT NULL,
    PRIMARY KEY (user_id, key)
);

CREATE INDEX IF NOT EXISTS member_preference_seq ON member_preference (user_id, seq);

-- The images of a member's custom covers, by the SHA-256 of their bytes, which member_novel.custom_cover names; an
-- image no novel names any more goes a day after its upload.
CREATE TABLE IF NOT EXISTS member_cover (
    user_id    bigint NOT NULL REFERENCES users ON DELETE CASCADE,
    sha256     char(64) NOT NULL,
    path       varchar(255) NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, sha256)
);

CREATE INDEX IF NOT EXISTS member_cover_created ON member_cover (created_at);

-- The sync device of the app that registered a push token, so that the sync rings a member's other devices only.
ALTER TABLE push_device ADD COLUMN IF NOT EXISTS sync_device_id uuid;

-- The member who reported a chapter, for an administrator alone.
ALTER TABLE chapters ADD COLUMN IF NOT EXISTS reported_by BIGINT REFERENCES users(id) ON DELETE SET NULL;

COMMIT;

BEGIN;

SET LOCAL lock_timeout = '5s';

-- The pair a shared shelf names: one of its member's own categories.
DO $$
BEGIN
    IF NOT EXISTS (SELECT FROM pg_constraint WHERE conrelid = 'member_category'::regclass
                   AND conname = 'member_category_user_id_uq') THEN
        ALTER TABLE member_category ADD CONSTRAINT member_category_user_id_uq UNIQUE (user_id, id);
    END IF;
END
$$;

-- The members' novels the catalogue does not hold yet, which a report that creates their edition links.
CREATE INDEX IF NOT EXISTS member_novel_unlinked ON member_novel (source, address) WHERE edition_id IS NULL;

-- Step 0: nothing deletes a work, an edition or a chapter any more, and a delete that would take a member's writing
-- with it aborts instead.
-- One member's report is enough for a chapter: the member who stored it, from the confirmation it replaces, else from
-- the member who created its edition, becomes its reporter, and no chapter goes with the account of its reporter. The
-- confirmation's column is gone once the old tables are.
DO $$
BEGIN
    IF EXISTS (SELECT FROM information_schema.columns
               WHERE table_schema = 'public' AND table_name = 'chapters' AND column_name = 'unconfirmed_by') THEN
        UPDATE chapters c
        SET reported_by = coalesce(c.unconfirmed_by, e.reported_by)
        FROM novel_editions e
        WHERE e.id = c.edition_id AND c.reported_by IS NULL AND c.content = ''
          AND coalesce(c.unconfirmed_by, e.reported_by) IS NOT NULL;

        UPDATE chapters SET unconfirmed_by = NULL WHERE unconfirmed_by IS NOT NULL;
    END IF;
END
$$;

DO $$
DECLARE
    fk record;
BEGIN
    FOR fk IN
        SELECT c.conrelid::regclass AS tbl, c.conname, pg_get_constraintdef(c.oid) AS definition
        FROM pg_constraint c
        JOIN pg_attribute a ON a.attrelid = c.conrelid AND a.attnum = c.conkey[1]
        WHERE c.contype = 'f' AND cardinality(c.conkey) = 1 AND c.confdeltype <> 'r'
          AND (c.conrelid::regclass::text, a.attname::text) IN (
              ('chapter_comment', 'chapter_id'), ('passage_annotation', 'chapter_id'), ('review', 'novel_id'),
              ('social_post', 'novel_id'), ('social_post', 'chapter_id'), ('social_showcase', 'novel_id'),
              ('notification', 'novel_id'), ('notification', 'chapter_id'), ('chapters', 'novel_id'),
              ('chapters', 'edition_id'), ('novel_editions', 'novel_id'))
    LOOP
        EXECUTE format('ALTER TABLE %s DROP CONSTRAINT %I, ADD CONSTRAINT %I %s ON DELETE RESTRICT', fk.tbl, fk.conname,
            fk.conname, regexp_replace(fk.definition, '\s+ON DELETE (CASCADE|SET NULL|SET DEFAULT|NO ACTION)$', ''));
    END LOOP;
END
$$;

-- The one gate of what a member wrote about a chapter: posts, quotes, profile comments, shares and excerpts. It opens to
-- the author and to whoever read that chapter or a later one of its edition, as the viewer's synced marks name them by
-- the id of the catalogue's chapter. A later chapter is one the edition holds after it in the order of the site, which
-- the server's numbers follow, and whose number at the site, when both have one, is not lower: a chapter a report added
-- late, before chapters already there, opens nothing but itself. Otherwise an item its author marked as a spoiler stays
-- closed, and an unmarked one follows the viewer's mode: open on a novel they have not started in any edition of its
-- work (READING), never open (ALWAYS), always open (NEVER). An item about no chapter is always open.
CREATE OR REPLACE FUNCTION spoiler_open(viewer bigint, author bigint, chapter bigint, marked boolean) RETURNS boolean
LANGUAGE sql STABLE AS $$
    SELECT chapter IS NULL OR viewer = author
        OR EXISTS (SELECT 1 FROM chapters place JOIN chapters later ON later.edition_id = place.edition_id
            AND later.chapter_number >= place.chapter_number
            AND (later.id = place.id OR (NOT later.listed_late AND (later.source_number IS NULL
                OR place.source_number IS NULL OR later.source_number >= place.source_number)))
            JOIN member_chapter mark ON mark.user_id = viewer AND mark.chapter_id = later.id AND mark.read
            WHERE place.id = chapter)
        OR (NOT marked AND CASE coalesce((SELECT spoiler_mode FROM social_preference WHERE user_id = viewer), 'READING')
            WHEN 'NEVER' THEN true
            WHEN 'READING' THEN NOT EXISTS (SELECT 1 FROM chapters place
                JOIN novel_editions edition ON edition.novel_id = place.novel_id
                JOIN member_novel novel ON novel.edition_id = edition.id AND novel.user_id = viewer
                JOIN member_chapter mark ON mark.member_novel_id = novel.id AND mark.read
                WHERE place.id = chapter)
            ELSE false END)
$$;

DO $$
DECLARE
    -- Every value group the copy fills is stamped with the time of the run, as a member's own change would be.
    now_ms constant bigint := floor(extract(epoch FROM clock_timestamp()) * 1000);
    r record;
    n bigint;
BEGIN
    IF to_regclass('public.library_entry') IS NULL THEN
        RETURN;
    END IF;

    -- The rows of the community before anything moves, compared with the same counts at the end.
    CREATE TEMP TABLE l2d_community (tbl text PRIMARY KEY, before bigint NOT NULL, removed bigint NOT NULL DEFAULT 0)
        ON COMMIT DROP;
    INSERT INTO l2d_community (tbl, before) VALUES
        ('chapter_comment', (SELECT count(*) FROM chapter_comment)),
        ('passage_annotation', (SELECT count(*) FROM passage_annotation)),
        ('quote_card', (SELECT count(*) FROM quote_card)),
        ('comment_reaction', (SELECT count(*) FROM comment_reaction)),
        ('comment_vote', (SELECT count(*) FROM comment_vote)),
        ('comment_mention', (SELECT count(*) FROM comment_mention)),
        ('social_post', (SELECT count(*) FROM social_post)),
        ('review', (SELECT count(*) FROM review)),
        ('social_showcase', (SELECT count(*) FROM social_showcase)),
        ('dm_message with a book', (SELECT count(*) FROM dm_message WHERE novel_id IS NOT NULL OR chapter_id IS NOT NULL)),
        ('notification', (SELECT count(*) FROM notification WHERE type <> 'NEW_CHAPTER'));

    -- Step 1: the legacy works are Chikari editions, whose chapters take their address there.
    IF EXISTS (SELECT FROM novel_editions WHERE source = 'legacy') THEN
        RAISE EXCEPTION 'An edition still has the source legacy: run the legacy-to-chikari conversion first';
    END IF;

    UPDATE chapters c SET source_number = c.chapter_number
    FROM novel_editions e
    WHERE e.id = c.edition_id AND e.source = 'chikari' AND c.source_number IS NULL;

    UPDATE chapters c SET address = target.address
    FROM (SELECT c2.id, e.address || '/' || trim_scale(c2.source_number)::text AS address
          FROM chapters c2 JOIN novel_editions e ON e.id = c2.edition_id
          WHERE e.source = 'chikari' AND c2.address IS NULL) AS target
    WHERE c.id = target.id
      AND NOT EXISTS (SELECT FROM chapters held WHERE held.edition_id = c.edition_id AND held.address = target.address)
      AND (SELECT count(*) FROM chapters twin JOIN novel_editions e ON e.id = twin.edition_id
           WHERE twin.edition_id = c.edition_id AND twin.address IS NULL
             AND e.address || '/' || trim_scale(twin.source_number)::text = target.address) = 1;

    FOR r IN
        SELECT c.id, e.source, e.address AS novel, c.chapter_number,
               (SELECT count(*) FROM chapter_comment x WHERE x.chapter_id = c.id)
               + (SELECT count(*) FROM passage_annotation x WHERE x.chapter_id = c.id)
               + (SELECT count(*) FROM social_post x WHERE x.chapter_id = c.id)
               + (SELECT count(*) FROM notification x WHERE x.chapter_id = c.id)
               + (SELECT count(*) FROM dm_message x WHERE x.chapter_id = c.id) AS community,
               (SELECT count(*) FROM chapter_progress x WHERE x.chapter_id = c.id)
               + (SELECT count(*) FROM chapter_favorite x WHERE x.chapter_id = c.id) AS marks
        FROM chapters c JOIN novel_editions e ON e.id = c.edition_id
        WHERE c.address IS NULL
        ORDER BY e.source, e.address, c.chapter_number
    LOOP
        RAISE NOTICE 'hand fix: chapter % (% %, number %) has no address; % community row(s), % mark(s) not copied',
            r.id, r.source, r.novel, r.chapter_number, r.community, r.marks;
    END LOOP;

    -- Step 2: an edition stored under a language variant of a site belongs to its family. Without a family edition at
    -- its address it is renamed; with one, it is folded into it chapter by chapter, by address, after its work, when
    -- another, is merged into the family edition's work as the API's merge does. The pairs are the identity of each
    -- variant in extensions/index.json, which psql cannot read from the database's container: a test of the API keeps
    -- this list equal to the index.
    CREATE TEMP TABLE l2d_pair (from_id bigint PRIMARY KEY, to_id bigint NOT NULL) ON COMMIT DROP;

    FOR r IN
        SELECT v.id AS variant, v.novel_id AS variant_work, f.family, fe.id AS family_edition,
               fe.novel_id AS family_work
        FROM novel_editions v
        JOIN (VALUES ('archiveofourown-fr', 'archiveofourown'), ('wattpad-fr', 'wattpad')) AS f(variant, family)
          ON f.variant = v.source
        LEFT JOIN novel_editions fe ON fe.source = f.family AND fe.address = v.address
        ORDER BY v.id
    LOOP
        IF r.family_edition IS NULL THEN
            UPDATE novel_editions SET source = r.family WHERE id = r.variant;
            RAISE NOTICE 'family: edition % renamed to %', r.variant, r.family;
            CONTINUE;
        END IF;

        RAISE NOTICE 'family: edition % (work %) folded into edition % (work %)', r.variant, r.variant_work,
            r.family_edition, r.family_work;

        IF r.variant_work <> r.family_work THEN
            IF EXISTS (SELECT FROM review a JOIN review k ON k.user_id = a.user_id
                       WHERE a.novel_id = r.variant_work AND k.novel_id = r.family_work) THEN
                RAISE EXCEPTION 'A member reviewed both works % and %: one review would go, the owner decides which',
                    r.family_work, r.variant_work;
            END IF;

            IF EXISTS (SELECT FROM social_showcase a JOIN social_showcase k ON k.user_id = a.user_id
                       WHERE a.novel_id = r.variant_work AND k.novel_id = r.family_work) THEN
                RAISE EXCEPTION 'A member showcases both works % and %: the owner decides which stays',
                    r.family_work, r.variant_work;
            END IF;

            UPDATE novel_editions SET novel_id = r.family_work, merged_at = now() WHERE novel_id = r.variant_work;
            UPDATE chapters SET novel_id = r.family_work WHERE novel_id = r.variant_work;

            UPDATE library_entry kept
               SET edition_id = absorbed.edition_id, status = absorbed.status, added_at = absorbed.added_at
              FROM library_entry absorbed
             WHERE kept.novel_id = r.family_work AND absorbed.novel_id = r.variant_work
               AND absorbed.user_id = kept.user_id
               AND (SELECT count(*) FROM chapter_progress p JOIN chapters c ON c.id = p.chapter_id
                     WHERE p.user_id = absorbed.user_id AND c.edition_id = absorbed.edition_id AND p.is_read)
                 > (SELECT count(*) FROM chapter_progress p JOIN chapters c ON c.id = p.chapter_id
                     WHERE p.user_id = kept.user_id AND c.edition_id = kept.edition_id AND p.is_read);
            DELETE FROM library_entry absorbed USING library_entry kept
             WHERE absorbed.novel_id = r.variant_work AND kept.novel_id = r.family_work
               AND kept.user_id = absorbed.user_id;
            UPDATE library_entry SET novel_id = r.family_work WHERE novel_id = r.variant_work;

            INSERT INTO category_novel (category_id, novel_id, user_id)
            SELECT category_id, r.family_work, user_id FROM category_novel WHERE novel_id = r.variant_work
            ON CONFLICT DO NOTHING;
            DELETE FROM category_novel WHERE novel_id = r.variant_work;

            DELETE FROM chapter_list_view absorbed USING chapter_list_view kept
             WHERE absorbed.novel_id = r.variant_work AND kept.novel_id = r.family_work
               AND kept.user_id = absorbed.user_id;
            UPDATE chapter_list_view SET novel_id = r.family_work WHERE novel_id = r.variant_work;

            UPDATE review SET novel_id = r.family_work WHERE novel_id = r.variant_work;
            UPDATE social_showcase SET novel_id = r.family_work WHERE novel_id = r.variant_work;
            UPDATE social_post SET novel_id = r.family_work WHERE novel_id = r.variant_work;
            UPDATE notification SET novel_id = r.family_work WHERE novel_id = r.variant_work;
            UPDATE dm_message SET novel_id = r.family_work WHERE novel_id = r.variant_work;

            INSERT INTO novel_genre (novel_id, genre_id)
            SELECT r.family_work, genre_id FROM novel_genre WHERE novel_id = r.variant_work
            ON CONFLICT DO NOTHING;
            DELETE FROM novel_genre WHERE novel_id = r.variant_work;

            UPDATE work_merge SET kept_novel_id = r.family_work WHERE kept_novel_id = r.variant_work;
            INSERT INTO work_merge (kept_novel_id, absorbed_novel_id, absorbed_title, merged_by)
            SELECT r.family_work, r.variant_work, title, NULL FROM novels WHERE id = r.variant_work;

            DELETE FROM novels WHERE id = r.variant_work;
        END IF;

        -- The chapters of the variant whose address the family edition holds: every row that names one moves to the
        -- family's, the marks merged as the reading's move did (read wins, the latest dates), then the variant's goes.
        TRUNCATE l2d_pair;
        INSERT INTO l2d_pair (from_id, to_id)
        SELECT v.id, f.id FROM chapters v
        JOIN chapters f ON f.edition_id = r.family_edition AND f.address = v.address
        WHERE v.edition_id = r.variant;

        UPDATE chapter_progress p SET chapter_id = pr.to_id
          FROM l2d_pair pr
         WHERE p.chapter_id = pr.from_id
           AND NOT EXISTS (SELECT FROM chapter_progress k WHERE k.user_id = p.user_id AND k.chapter_id = pr.to_id);
        UPDATE chapter_progress k
           SET is_read = k.is_read OR p.is_read, scroll_position = greatest(k.scroll_position, p.scroll_position),
               read_at = greatest(k.read_at, p.read_at), last_opened_at = greatest(k.last_opened_at, p.last_opened_at),
               last_finished_at = greatest(k.last_finished_at, p.last_finished_at)
          FROM l2d_pair pr JOIN chapter_progress p ON p.chapter_id = pr.from_id
         WHERE k.chapter_id = pr.to_id AND k.user_id = p.user_id;
        DELETE FROM chapter_progress p USING l2d_pair pr WHERE p.chapter_id = pr.from_id;

        UPDATE chapter_favorite f SET chapter_id = pr.to_id
          FROM l2d_pair pr
         WHERE f.chapter_id = pr.from_id
           AND NOT EXISTS (SELECT FROM chapter_favorite k WHERE k.user_id = f.user_id AND k.chapter_id = pr.to_id);
        DELETE FROM chapter_favorite f USING l2d_pair pr WHERE f.chapter_id = pr.from_id;

        -- A reaction the member made with the same emoji on the same passage of the family chapter already is the one
        -- uq_passage_annotation_reaction_once allows: the variant's goes, and the count of the community expects it.
        WITH dropped AS (
            DELETE FROM passage_annotation p
             USING l2d_pair pr, passage_annotation k
             WHERE p.chapter_id = pr.from_id AND p.kind = 'REACTION'
               AND k.chapter_id = pr.to_id AND k.kind = 'REACTION' AND k.user_id = p.user_id
               AND k.block_index = p.block_index AND k.text_hash = p.text_hash
               AND regexp_replace(k.emoji, E'[︎️]', '', 'g') = regexp_replace(p.emoji, E'[︎️]', '', 'g')
               AND NOT EXISTS (SELECT FROM passage_annotation child WHERE child.parent_id = p.id)
               AND NOT EXISTS (SELECT FROM quote_card q WHERE q.quote_id = p.id)
               AND NOT EXISTS (SELECT FROM social_post s WHERE s.quote_id = p.id)
               AND NOT EXISTS (SELECT FROM dm_message d WHERE d.quote_id = p.id)
            RETURNING p.id)
        SELECT count(*) INTO n FROM dropped;
        UPDATE l2d_community SET removed = removed + n WHERE tbl = 'passage_annotation';

        UPDATE passage_annotation x SET chapter_id = pr.to_id FROM l2d_pair pr WHERE x.chapter_id = pr.from_id;
        UPDATE chapter_comment x SET chapter_id = pr.to_id FROM l2d_pair pr WHERE x.chapter_id = pr.from_id;
        UPDATE social_post x SET chapter_id = pr.to_id FROM l2d_pair pr WHERE x.chapter_id = pr.from_id;
        UPDATE notification x SET chapter_id = pr.to_id FROM l2d_pair pr WHERE x.chapter_id = pr.from_id;
        UPDATE dm_message x SET chapter_id = pr.to_id FROM l2d_pair pr WHERE x.chapter_id = pr.from_id;

        -- Under RESTRICT, a row the fold missed makes this delete fail instead of going with its chapter.
        DELETE FROM chapters WHERE id IN (SELECT from_id FROM l2d_pair);

        -- The chapters the family edition lacks join it after its own, opening nothing but themselves in the gate.
        UPDATE chapters c
           SET edition_id = r.family_edition, novel_id = r.family_work, chapter_number = moved.number,
               listed_late = true
          FROM (SELECT id, row_number() OVER (ORDER BY chapter_number, id)
                           + (SELECT coalesce(max(f.chapter_number), 0) FROM chapters f
                              WHERE f.edition_id = r.family_edition) AS number
                FROM chapters WHERE edition_id = r.variant) AS moved
         WHERE c.id = moved.id;

        UPDATE novel_editions f SET reported_by = coalesce(f.reported_by, v.reported_by)
          FROM novel_editions v WHERE f.id = r.family_edition AND v.id = r.variant;
        UPDATE library_entry SET edition_id = r.family_edition WHERE edition_id = r.variant;

        DELETE FROM novel_editions WHERE id = r.variant;
    END LOOP;

    -- Step 3: the novels of each member, at the edition and under the family key the catalogue holds them: those of the
    -- library, in it since they were added, and those the member marked a chapter of, out of it.
    CREATE TEMP TABLE l2d_novel ON COMMIT DROP AS
    SELECT held.user_id, e.id AS edition_id, e.source, e.address, e.novel_id,
           (SELECT le.added_at AT TIME ZONE 'UTC' FROM library_entry le
            WHERE le.user_id = held.user_id AND le.edition_id = e.id) AS favorite_at
    FROM (SELECT user_id, edition_id FROM library_entry
          UNION SELECT p.user_id, c.edition_id FROM chapter_progress p JOIN chapters c ON c.id = p.chapter_id
                WHERE c.address IS NOT NULL
          UNION SELECT f.user_id, c.edition_id FROM chapter_favorite f JOIN chapters c ON c.id = f.chapter_id
                WHERE c.address IS NOT NULL) AS held
    JOIN novel_editions e ON e.id = held.edition_id;

    INSERT INTO member_sync_state (user_id)
    SELECT DISTINCT user_id FROM l2d_novel
    UNION SELECT user_id FROM categories
    UNION SELECT id FROM users WHERE preferences IS NOT NULL
    UNION SELECT user_id FROM library_shelf_preference
    UNION SELECT user_id FROM chapter_list_view WHERE novel_id IS NULL
    ON CONFLICT DO NOTHING;

    -- The chapter list settings of a novel, Mihon's bitmask: the setting of the novel, else the member's default.
    WITH added AS (
        INSERT INTO member_novel (user_id, source, address, title, author, cover_url, status, favorite_at,
                                  favorite_changed_at, chapter_flags, chapter_flags_changed_at, edition_id, seq)
        SELECT h.user_id, h.source, h.address, left(n.title, 255), nullif(left(n.author, 255), ''),
               CASE WHEN n.cover_image_url LIKE 'https://%' THEN left(n.cover_image_url, 500) END,
               CASE n.status WHEN 'ONGOING' THEN 1 WHEN 'COMPLETED' THEN 2 ELSE 0 END,
               h.favorite_at, CASE WHEN h.favorite_at IS NULL THEN 0 ELSE now_ms END,
               CASE WHEN own.user_id IS NULL AND base.user_id IS NULL THEN 0 ELSE
                   (CASE coalesce(own.read_filter, base.read_filter) WHEN 'UNREAD' THEN 2 WHEN 'IN_PROGRESS' THEN 2
                        WHEN 'READ' THEN 4 ELSE 0 END)
                   | (CASE WHEN coalesce(own.bookmarked_only, base.bookmarked_only) THEN 32 ELSE 0 END)
                   | (CASE coalesce(own.sort_by, base.sort_by, 'NUMBER') WHEN 'ADDED_AT' THEN 512 WHEN 'TITLE' THEN 768
                        ELSE 256 END)
                   | (CASE coalesce(own.sort_direction, base.sort_direction) WHEN 'ASC' THEN 1 ELSE 0 END)
                   | (CASE coalesce(own.display_mode, base.display_mode) WHEN 'NUMBER_ONLY' THEN 1048576 ELSE 0 END)
               END,
               CASE WHEN own.user_id IS NULL AND base.user_id IS NULL THEN 0 ELSE now_ms END,
               h.edition_id,
               s.last_seq + row_number() OVER (PARTITION BY h.user_id ORDER BY h.favorite_at NULLS LAST, h.edition_id)
        FROM l2d_novel h
        JOIN novels n ON n.id = h.novel_id
        JOIN member_sync_state s ON s.user_id = h.user_id
        LEFT JOIN chapter_list_view own ON own.user_id = h.user_id AND own.novel_id = h.novel_id
        LEFT JOIN chapter_list_view base ON base.user_id = h.user_id AND base.novel_id IS NULL
        WHERE NOT EXISTS (SELECT FROM member_novel m
                          WHERE m.user_id = h.user_id AND m.source = h.source AND m.address = h.address)
        ON CONFLICT DO NOTHING
        RETURNING user_id, seq)
    UPDATE member_sync_state s SET last_seq = greatest(s.last_seq, a.seq)
    FROM (SELECT user_id, max(seq) AS seq FROM added GROUP BY user_id) a WHERE s.user_id = a.user_id;

    -- Step 4: the categories, under a uuid derived from their old id, in their order; then a category per reading
    -- status the member used (decision D1), unless one of that name exists, after the member's own.
    WITH added AS (
        INSERT INTO member_category (user_id, uuid, name, name_changed_at, position, position_changed_at, seq)
        SELECT c.user_id, md5('category:' || c.id)::uuid, left(c.name, 100), now_ms,
               row_number() OVER (PARTITION BY c.user_id ORDER BY c.position, c.id) - 1, now_ms,
               s.last_seq + row_number() OVER (PARTITION BY c.user_id ORDER BY c.position, c.id)
        FROM categories c JOIN member_sync_state s ON s.user_id = c.user_id
        WHERE NOT EXISTS (SELECT FROM member_category m
                          WHERE m.user_id = c.user_id AND m.uuid = md5('category:' || c.id)::uuid)
        ON CONFLICT DO NOTHING
        RETURNING user_id, seq)
    UPDATE member_sync_state s SET last_seq = greatest(s.last_seq, a.seq)
    FROM (SELECT user_id, max(seq) AS seq FROM added GROUP BY user_id) a WHERE s.user_id = a.user_id;

    CREATE TEMP TABLE l2d_status ON COMMIT DROP AS
    SELECT used.user_id, used.status, label.name, label.rank,
           coalesce((SELECT m.uuid FROM member_category m
                     WHERE m.user_id = used.user_id AND m.deleted_at IS NULL AND lower(m.name) = lower(label.name)
                       AND m.uuid <> md5('status:' || used.user_id || ':' || used.status)::uuid
                     ORDER BY m.id LIMIT 1),
                    md5('status:' || used.user_id || ':' || used.status)::uuid) AS uuid
    FROM (SELECT DISTINCT user_id, status FROM library_entry) AS used
    JOIN (VALUES ('PLAN_TO_READ', 'À lire', 1), ('READING', 'En cours', 2), ('COMPLETED', 'Terminé', 3),
                 ('PAUSED', 'En pause', 4)) AS label(status, name, rank) ON label.status = used.status;

    WITH added AS (
        INSERT INTO member_category (user_id, uuid, name, name_changed_at, position, position_changed_at, seq)
        SELECT t.user_id, t.uuid, t.name, now_ms,
               (SELECT coalesce(max(m.position) + 1, 0) FROM member_category m WHERE m.user_id = t.user_id)
               + row_number() OVER (PARTITION BY t.user_id ORDER BY t.rank) - 1, now_ms,
               s.last_seq + row_number() OVER (PARTITION BY t.user_id ORDER BY t.rank)
        FROM l2d_status t JOIN member_sync_state s ON s.user_id = t.user_id
        WHERE NOT EXISTS (SELECT FROM member_category m WHERE m.user_id = t.user_id AND m.uuid = t.uuid)
        ON CONFLICT DO NOTHING
        RETURNING user_id, seq)
    UPDATE member_sync_state s SET last_seq = greatest(s.last_seq, a.seq)
    FROM (SELECT user_id, max(seq) AS seq FROM added GROUP BY user_id) a WHERE s.user_id = a.user_id;

    -- The memberships: each shelf of a library novel at the edition the member reads it in, and its status category.
    CREATE TEMP TABLE l2d_membership ON COMMIT DROP AS
    SELECT cn.user_id, mn.id AS member_novel_id, md5('category:' || cn.category_id)::uuid AS uuid
    FROM category_novel cn
    JOIN library_entry le ON le.user_id = cn.user_id AND le.novel_id = cn.novel_id
    JOIN novel_editions e ON e.id = le.edition_id
    JOIN member_novel mn ON mn.user_id = cn.user_id AND mn.source = e.source AND mn.address = e.address
    UNION
    SELECT le.user_id, mn.id, t.uuid
    FROM library_entry le
    JOIN l2d_status t ON t.user_id = le.user_id AND t.status = le.status
    JOIN novel_editions e ON e.id = le.edition_id
    JOIN member_novel mn ON mn.user_id = le.user_id AND mn.source = e.source AND mn.address = e.address;

    WITH added AS (
        INSERT INTO member_novel_category (member_novel_id, category_id, user_id, member, changed_at, seq)
        SELECT ms.member_novel_id, mc.id, ms.user_id, true, now_ms,
               s.last_seq + row_number() OVER (PARTITION BY ms.user_id ORDER BY ms.member_novel_id, mc.id)
        FROM l2d_membership ms
        JOIN member_category mc ON mc.user_id = ms.user_id AND mc.uuid = ms.uuid
        JOIN member_sync_state s ON s.user_id = ms.user_id
        WHERE NOT EXISTS (SELECT FROM member_novel_category x
                          WHERE x.member_novel_id = ms.member_novel_id AND x.category_id = mc.id)
        ON CONFLICT DO NOTHING
        RETURNING user_id, seq)
    UPDATE member_sync_state s SET last_seq = greatest(s.last_seq, a.seq)
    FROM (SELECT user_id, max(seq) AS seq FROM added GROUP BY user_id) a WHERE s.user_id = a.user_id;

    -- Step 5: the marks and the history of each chapter with an address. A position was a percentage: the chapter
    -- resumes at its top.
    WITH marked AS (
        SELECT user_id, chapter_id, bool_or(is_read) AS is_read, max(opened) AS opened, max(finished) AS finished,
               bool_or(bookmark) AS bookmark
        FROM (SELECT user_id, chapter_id, is_read, coalesce(last_opened_at, read_at AT TIME ZONE 'UTC') AS opened,
                     last_finished_at AS finished, false AS bookmark
              FROM chapter_progress
              UNION ALL
              SELECT user_id, chapter_id, false, NULL, NULL, true FROM chapter_favorite) AS rows
        GROUP BY user_id, chapter_id),
    added AS (
        INSERT INTO member_chapter (member_novel_id, user_id, address, name, number, read, read_changed_at, bookmark,
                                    bookmark_changed_at, finished_at, finished_changed_at, last_read_at,
                                    last_read_changed_at, chapter_id, seq)
        SELECT mn.id, m.user_id, c.address, left(c.title, 255), coalesce(c.source_number, c.chapter_number)::real,
               m.is_read, CASE WHEN m.is_read THEN now_ms ELSE 0 END,
               m.bookmark, CASE WHEN m.bookmark THEN now_ms ELSE 0 END,
               m.finished, CASE WHEN m.finished IS NULL THEN 0 ELSE now_ms END,
               m.opened, CASE WHEN m.opened IS NULL THEN 0 ELSE now_ms END,
               c.id, s.last_seq + row_number() OVER (PARTITION BY m.user_id ORDER BY mn.id, c.chapter_number, c.id)
        FROM marked m
        JOIN chapters c ON c.id = m.chapter_id AND c.address IS NOT NULL
        JOIN novel_editions e ON e.id = c.edition_id
        JOIN member_novel mn ON mn.user_id = m.user_id AND mn.source = e.source AND mn.address = e.address
        JOIN member_sync_state s ON s.user_id = m.user_id
        WHERE NOT EXISTS (SELECT FROM member_chapter x WHERE x.member_novel_id = mn.id AND x.address = c.address)
        ON CONFLICT DO NOTHING
        RETURNING user_id, seq)
    UPDATE member_sync_state s SET last_seq = greatest(s.last_seq, a.seq)
    FROM (SELECT user_id, max(seq) AS seq FROM added GROUP BY user_id) a WHERE s.user_id = a.user_id;

    -- Step 6: the preferences that follow a member between devices (decision D10), under the keys of the app.
    CREATE TEMP TABLE l2d_preference (user_id bigint, key text, value jsonb) ON COMMIT DROP;

    FOR r IN SELECT id, preferences FROM users WHERE preferences IS NOT NULL AND preferences <> '' LOOP
        BEGIN
            INSERT INTO l2d_preference
            SELECT r.id, k.key, k.value
            FROM jsonb_each(CAST(r.preferences AS jsonb)) AS k
            WHERE k.key IN ('themeMode', 'accent', 'appTheme', 'pureBlack', 'inTextComments', 'inTextReactions')
            UNION ALL
            SELECT r.id, CASE WHEN k.key IN ('inTextComments', 'inTextReactions') THEN k.key ELSE 'reader.' || k.key END,
                   k.value
            FROM jsonb_each(CASE jsonb_typeof(CAST(r.preferences AS jsonb) -> 'reader') WHEN 'object'
                                 THEN CAST(r.preferences AS jsonb) -> 'reader' ELSE '{}' END) AS k
            WHERE k.key IN ('themeId', 'fontId', 'fontSize', 'lineHeight', 'paragraphGap', 'justify', 'keepScreenOn',
                            'fullscreen', 'margin', 'inTextComments', 'inTextReactions');
        EXCEPTION WHEN invalid_text_representation OR invalid_parameter_value OR datatype_mismatch THEN
            RAISE NOTICE 'hand fix: the preferences of member % are not a JSON object and were not copied', r.id;
        END;
    END LOOP;

    INSERT INTO l2d_preference
    SELECT p.user_id, 'askCategory', to_jsonb(p.mode = 'ASK') FROM library_shelf_preference p
    UNION ALL
    SELECT p.user_id, 'defaultCategory', to_jsonb(md5('category:' || p.category_id)::uuid::text)
    FROM library_shelf_preference p WHERE p.mode = 'CATEGORY'
    UNION ALL
    SELECT v.user_id, k.key, to_jsonb(k.value)
    FROM chapter_list_view v
    CROSS JOIN LATERAL (VALUES
        ('defaultChapterFilterRead', CASE v.read_filter WHEN 'UNREAD' THEN 2 WHEN 'IN_PROGRESS' THEN 2
             WHEN 'READ' THEN 4 WHEN 'ALL' THEN 0 END),
        ('defaultChapterFilterBookmarked', CASE WHEN v.bookmarked_only THEN 32 WHEN NOT v.bookmarked_only THEN 0 END),
        ('defaultChapterSort', CASE v.sort_by WHEN 'NUMBER' THEN 256 WHEN 'ADDED_AT' THEN 512 WHEN 'TITLE' THEN 768 END),
        ('defaultChapterSortDirection', CASE v.sort_direction WHEN 'ASC' THEN 1 WHEN 'DESC' THEN 0 END),
        ('defaultChapterDisplay', CASE v.display_mode WHEN 'NUMBER_ONLY' THEN 1048576 WHEN 'TITLE_AND_NUMBER' THEN 0 END))
        AS k(key, value)
    WHERE v.novel_id IS NULL AND k.value IS NOT NULL;

    WITH added AS (
        INSERT INTO member_preference (user_id, key, value, changed_at, seq)
        SELECT p.user_id, p.key, p.value, now_ms,
               s.last_seq + row_number() OVER (PARTITION BY p.user_id ORDER BY p.key)
        FROM l2d_preference p JOIN member_sync_state s ON s.user_id = p.user_id
        WHERE jsonb_typeof(p.value) <> 'null'
          AND NOT EXISTS (SELECT FROM member_preference x WHERE x.user_id = p.user_id AND x.key = p.key)
        ON CONFLICT DO NOTHING
        RETURNING user_id, seq)
    UPDATE member_sync_state s SET last_seq = greatest(s.last_seq, a.seq)
    FROM (SELECT user_id, max(seq) AS seq FROM added GROUP BY user_id) a WHERE s.user_id = a.user_id;

    -- Step 7: the shared shelves name the copied categories. The new id of one shelf can be the old id of another of
    -- the same member, which an UPDATE in place would collide with on the primary key: the pairs are staged aside,
    -- then the old rows go and the new ones come.
    IF EXISTS (SELECT FROM pg_constraint WHERE conrelid = 'social_shared_shelf'::regclass AND contype = 'f'
               AND confrelid = 'categories'::regclass) THEN
        ALTER TABLE social_shared_shelf DROP CONSTRAINT social_shared_shelf_user_id_shelf_id_fkey;

        CREATE TEMP TABLE l2d_shelf ON COMMIT DROP AS
        SELECT s.user_id, s.shelf_id AS old_id, m.id AS new_id
        FROM social_shared_shelf s
        JOIN member_category m ON m.user_id = s.user_id AND m.uuid = md5('category:' || s.shelf_id)::uuid;

        DELETE FROM social_shared_shelf s USING l2d_shelf t WHERE s.user_id = t.user_id AND s.shelf_id = t.old_id;
        INSERT INTO social_shared_shelf (user_id, shelf_id) SELECT user_id, new_id FROM l2d_shelf;

        ALTER TABLE social_shared_shelf ADD CONSTRAINT social_shared_shelf_user_id_shelf_id_fkey
            FOREIGN KEY (user_id, shelf_id) REFERENCES member_category (user_id, id) ON DELETE CASCADE;
    END IF;

    -- Step 8: the app announces new chapters itself (decision D4).
    DELETE FROM notification WHERE type = 'NEW_CHAPTER';

    IF EXISTS (SELECT FROM pg_constraint WHERE conrelid = 'notification'::regclass
               AND conname = 'notification_type_check' AND pg_get_constraintdef(oid) LIKE '%NEW_CHAPTER%') THEN
        ALTER TABLE notification DROP CONSTRAINT notification_type_check;
        ALTER TABLE notification ADD CONSTRAINT notification_type_check
            CHECK (type IN ('COMMENT_REPLY', 'MENTION', 'REACTION'));
    END IF;

    -- Step 10: what each member holds in the old tables is in their rows, kind by kind.
    FOR r IN
        WITH per AS (
            SELECT u.id AS user_id,
                   (SELECT count(*) FROM library_entry le WHERE le.user_id = u.id) AS library,
                   (SELECT count(*) FROM library_entry le JOIN novel_editions e ON e.id = le.edition_id
                    WHERE le.user_id = u.id AND EXISTS (SELECT FROM member_novel m WHERE m.user_id = u.id
                        AND m.source = e.source AND m.address = e.address)) AS library_copied,
                   (SELECT count(*) FROM categories c WHERE c.user_id = u.id) AS categories,
                   (SELECT count(*) FROM categories c WHERE c.user_id = u.id AND EXISTS (SELECT FROM member_category m
                        WHERE m.user_id = u.id AND m.uuid = md5('category:' || c.id)::uuid)) AS categories_copied,
                   (SELECT count(*) FROM category_novel cn
                    JOIN library_entry le ON le.user_id = cn.user_id AND le.novel_id = cn.novel_id
                    WHERE cn.user_id = u.id) AS memberships,
                   (SELECT count(*) FROM category_novel cn WHERE cn.user_id = u.id AND NOT EXISTS (SELECT FROM
                        library_entry le WHERE le.user_id = cn.user_id AND le.novel_id = cn.novel_id)) AS shelved_out,
                   (SELECT count(*) FROM category_novel cn
                    JOIN library_entry le ON le.user_id = cn.user_id AND le.novel_id = cn.novel_id
                    JOIN novel_editions e ON e.id = le.edition_id
                    JOIN member_novel mn ON mn.user_id = u.id AND mn.source = e.source AND mn.address = e.address
                    JOIN member_category mc ON mc.user_id = u.id AND mc.uuid = md5('category:' || cn.category_id)::uuid
                    JOIN member_novel_category x ON x.member_novel_id = mn.id AND x.category_id = mc.id
                    WHERE cn.user_id = u.id) AS memberships_copied,
                   (SELECT count(*) FROM chapter_progress p JOIN chapters c ON c.id = p.chapter_id
                    WHERE p.user_id = u.id AND p.is_read AND c.address IS NOT NULL) AS reads,
                   (SELECT count(*) FROM chapter_progress p JOIN chapters c ON c.id = p.chapter_id
                    JOIN novel_editions e ON e.id = c.edition_id
                    JOIN member_novel mn ON mn.user_id = u.id AND mn.source = e.source AND mn.address = e.address
                    JOIN member_chapter mc ON mc.member_novel_id = mn.id AND mc.address = c.address
                    WHERE p.user_id = u.id AND p.is_read) AS reads_copied,
                   (SELECT count(*) FROM chapter_favorite f JOIN chapters c ON c.id = f.chapter_id
                    WHERE f.user_id = u.id AND c.address IS NOT NULL) AS bookmarks,
                   (SELECT count(*) FROM chapter_favorite f JOIN chapters c ON c.id = f.chapter_id
                    JOIN novel_editions e ON e.id = c.edition_id
                    JOIN member_novel mn ON mn.user_id = u.id AND mn.source = e.source AND mn.address = e.address
                    JOIN member_chapter mc ON mc.member_novel_id = mn.id AND mc.address = c.address
                    WHERE f.user_id = u.id) AS bookmarks_copied,
                   (SELECT count(*) FROM chapter_progress p JOIN chapters c ON c.id = p.chapter_id
                    WHERE p.user_id = u.id AND c.address IS NULL)
                   + (SELECT count(*) FROM chapter_favorite f JOIN chapters c ON c.id = f.chapter_id
                      WHERE f.user_id = u.id AND c.address IS NULL) AS marks_without_address,
                   (SELECT count(*) FROM member_novel m WHERE m.user_id = u.id AND m.favorite_at IS NOT NULL) AS novels_after,
                   (SELECT count(*) FROM member_category m WHERE m.user_id = u.id) AS categories_after,
                   (SELECT count(*) FROM member_novel_category m WHERE m.user_id = u.id AND m.member) AS memberships_after,
                   (SELECT count(*) FROM member_chapter m WHERE m.user_id = u.id AND m.read) AS reads_after,
                   (SELECT count(*) FROM member_chapter m WHERE m.user_id = u.id AND m.bookmark) AS bookmarks_after,
                   (SELECT last_seq FROM member_sync_state s WHERE s.user_id = u.id) AS last_seq
            FROM users u)
        SELECT * FROM per
        WHERE library + categories + memberships + reads + bookmarks + marks_without_address + novels_after
              + categories_after > 0
        ORDER BY user_id
    LOOP
        RAISE NOTICE 'member %: library % -> %, categories % -> %, memberships % -> %, read % -> %, bookmarks % -> %, marks without address %, memberships out of the library %, last seq %',
            r.user_id, r.library, r.novels_after, r.categories, r.categories_after, r.memberships, r.memberships_after,
            r.reads, r.reads_after, r.bookmarks, r.bookmarks_after, r.marks_without_address, r.shelved_out,
            r.last_seq;

        IF r.library_copied <> r.library OR r.categories_copied <> r.categories
           OR r.memberships_copied <> r.memberships OR r.reads_copied <> r.reads
           OR r.bookmarks_copied <> r.bookmarks THEN
            RAISE EXCEPTION 'member %: library %/%, categories %/%, memberships %/%, read %/%, bookmarks %/% copied',
                r.user_id, r.library_copied, r.library, r.categories_copied, r.categories, r.memberships_copied,
                r.memberships, r.reads_copied, r.reads, r.bookmarks_copied, r.bookmarks;
        END IF;
    END LOOP;

    -- Per table, the rows of the community are all there, and none names a work or a chapter that does not exist.
    FOR r IN
        SELECT t.tbl, t.before, t.removed, CASE t.tbl
            WHEN 'chapter_comment' THEN (SELECT count(*) FROM chapter_comment)
            WHEN 'passage_annotation' THEN (SELECT count(*) FROM passage_annotation)
            WHEN 'quote_card' THEN (SELECT count(*) FROM quote_card)
            WHEN 'comment_reaction' THEN (SELECT count(*) FROM comment_reaction)
            WHEN 'comment_vote' THEN (SELECT count(*) FROM comment_vote)
            WHEN 'comment_mention' THEN (SELECT count(*) FROM comment_mention)
            WHEN 'social_post' THEN (SELECT count(*) FROM social_post)
            WHEN 'review' THEN (SELECT count(*) FROM review)
            WHEN 'social_showcase' THEN (SELECT count(*) FROM social_showcase)
            WHEN 'dm_message with a book' THEN (SELECT count(*) FROM dm_message
                                               WHERE novel_id IS NOT NULL OR chapter_id IS NOT NULL)
            WHEN 'notification' THEN (SELECT count(*) FROM notification) END AS after
        FROM l2d_community t ORDER BY t.tbl
    LOOP
        RAISE NOTICE 'table %: % -> % (% expected to go)', r.tbl, r.before, r.after, r.removed;

        IF r.after <> r.before - r.removed THEN
            RAISE EXCEPTION 'table %: % rows before, % after, % expected to go', r.tbl, r.before, r.after, r.removed;
        END IF;
    END LOOP;

    FOR r IN
        SELECT 'chapter_comment.chapter_id' AS what, count(*) AS n FROM chapter_comment x
         WHERE NOT EXISTS (SELECT FROM chapters c WHERE c.id = x.chapter_id)
        UNION ALL SELECT 'passage_annotation.chapter_id', count(*) FROM passage_annotation x
         WHERE NOT EXISTS (SELECT FROM chapters c WHERE c.id = x.chapter_id)
        UNION ALL SELECT 'social_post.novel_id', count(*) FROM social_post x
         WHERE x.novel_id IS NOT NULL AND NOT EXISTS (SELECT FROM novels n WHERE n.id = x.novel_id)
        UNION ALL SELECT 'social_post.chapter_id', count(*) FROM social_post x
         WHERE x.chapter_id IS NOT NULL AND NOT EXISTS (SELECT FROM chapters c WHERE c.id = x.chapter_id)
        UNION ALL SELECT 'review.novel_id', count(*) FROM review x
         WHERE NOT EXISTS (SELECT FROM novels n WHERE n.id = x.novel_id)
        UNION ALL SELECT 'social_showcase.novel_id', count(*) FROM social_showcase x
         WHERE NOT EXISTS (SELECT FROM novels n WHERE n.id = x.novel_id)
        UNION ALL SELECT 'notification.novel_id', count(*) FROM notification x
         WHERE x.novel_id IS NOT NULL AND NOT EXISTS (SELECT FROM novels n WHERE n.id = x.novel_id)
        UNION ALL SELECT 'notification.chapter_id', count(*) FROM notification x
         WHERE x.chapter_id IS NOT NULL AND NOT EXISTS (SELECT FROM chapters c WHERE c.id = x.chapter_id)
        UNION ALL SELECT 'dm_message.novel_id', count(*) FROM dm_message x
         WHERE x.novel_id IS NOT NULL AND NOT EXISTS (SELECT FROM novels n WHERE n.id = x.novel_id)
        UNION ALL SELECT 'dm_message.chapter_id', count(*) FROM dm_message x
         WHERE x.chapter_id IS NOT NULL AND NOT EXISTS (SELECT FROM chapters c WHERE c.id = x.chapter_id)
    LOOP
        IF r.n > 0 THEN
            RAISE EXCEPTION '% row(s) of % name a work or a chapter that does not exist', r.n, r.what;
        END IF;
    END LOOP;

    -- Step 11: the old tables and columns go, which ends this block for good. The text of the chapters goes with them:
    -- an annotation on a chapter with text must hold the neighbours of its paragraph first, which nothing can fill
    -- once the text is gone, and every chapter must hold the address the app reads it at.
    SELECT count(*) INTO n FROM passage_annotation a JOIN chapters c ON c.id = a.chapter_id
    WHERE c.content <> '' AND a.prev_hash IS NULL AND a.next_hash IS NULL AND a.excerpt IS NULL;

    IF n > 0 THEN
        RAISE EXCEPTION '% annotation(s) on a chapter with text still wait for their neighbours: let the passage anchor backfill of the release before finish first',
            n;
    END IF;

    SELECT count(*) INTO n FROM chapters WHERE address IS NULL;

    IF n > 0 THEN
        RAISE EXCEPTION '% chapter(s) have no address: fix them by hand, as the notices of step 1 list them', n;
    END IF;

    DROP TABLE IF EXISTS chapter_progress, chapter_favorite, chapter_list_view, library_shelf_preference,
        category_novel, categories, library_entry, novel_genre, genres;
    DROP FUNCTION IF EXISTS fill_shelf_member_owner();

    ALTER TABLE users DROP COLUMN IF EXISTS preferences, DROP COLUMN IF EXISTS auto_library_update;
    ALTER TABLE push_device DROP COLUMN IF EXISTS chapters_enabled;

    ALTER TABLE novels
        DROP COLUMN IF EXISTS slug, DROP COLUMN IF EXISTS description, DROP COLUMN IF EXISTS status,
        DROP COLUMN IF EXISTS is_featured, DROP COLUMN IF EXISTS is_nsfw, DROP COLUMN IF EXISTS source,
        DROP COLUMN IF EXISTS source_id, DROP COLUMN IF EXISTS source_slug, DROP COLUMN IF EXISTS source_chapter_count,
        DROP COLUMN IF EXISTS source_latest_number, DROP COLUMN IF EXISTS source_last_chapter_at,
        DROP COLUMN IF EXISTS last_synced_at;

    ALTER TABLE novel_editions
        DROP COLUMN IF EXISTS chapter_count, DROP COLUMN IF EXISTS latest_number,
        DROP COLUMN IF EXISTS last_chapter_at, DROP COLUMN IF EXISTS last_checked_at,
        DROP COLUMN IF EXISTS reported_check_at, DROP COLUMN IF EXISTS reported_check_by,
        DROP COLUMN IF EXISTS pending_sheet_change, DROP COLUMN IF EXISTS pending_sheet_by;

    ALTER TABLE chapters
        DROP COLUMN IF EXISTS content, DROP COLUMN IF EXISTS locked, DROP COLUMN IF EXISTS updated_at,
        DROP COLUMN IF EXISTS unconfirmed_by, ALTER COLUMN address SET NOT NULL;

    DROP INDEX IF EXISTS idx_chapters_novel_number;
    CREATE INDEX IF NOT EXISTS idx_chapters_novel ON chapters (novel_id);
END
$$;

COMMIT;

SET lock_timeout = '5s';

SELECT EXISTS (SELECT FROM pg_index i JOIN pg_class c ON c.oid = i.indexrelid
               WHERE c.relname = 'idx_chapters_edition_id' AND NOT i.indisvalid) AS edition_id_invalid \gset
\if :edition_id_invalid
DROP INDEX CONCURRENTLY idx_chapters_edition_id;
\endif

CREATE INDEX CONCURRENTLY IF NOT EXISTS idx_chapters_edition_id ON chapters (edition_id, id)
    WHERE address IS NOT NULL;

SELECT EXISTS (SELECT FROM pg_index i JOIN pg_class c ON c.oid = i.indexrelid
               WHERE c.relname = 'idx_chapters_reported_by' AND NOT i.indisvalid) AS reported_by_invalid \gset
\if :reported_by_invalid
DROP INDEX CONCURRENTLY idx_chapters_reported_by;
\endif

CREATE INDEX CONCURRENTLY IF NOT EXISTS idx_chapters_reported_by ON chapters (reported_by)
    WHERE reported_by IS NOT NULL;

-- The editions of the novels the API created while migration 21 ran. That migration gives every novel an edition, then
-- gives each chapter and library entry the edition of its novel; the API keeps serving meanwhile, and a novel it
-- created in between has no edition, so its chapters cannot take theirs and the migration stops on the key to
-- novel_editions. This file is named to run just before it: on a database where it stopped half-way, the late novels
-- receive their edition as the seeding of migration 21 gives it, and migration 21 then resumes. It acts only while
-- novel_editions exists and an edition column is not yet NOT NULL: a new database and a migrated one skip it.
DO $$
BEGIN
    IF to_regclass('novel_editions') IS NULL THEN
        RETURN;
    END IF;

    IF EXISTS (SELECT FROM pg_attribute WHERE attrelid = 'chapters'::regclass AND attname = 'edition_id'
               AND NOT attisdropped AND attnotnull)
       AND EXISTS (SELECT FROM pg_attribute WHERE attrelid = 'library_entry'::regclass AND attname = 'edition_id'
                   AND NOT attisdropped AND attnotnull) THEN
        RETURN;
    END IF;

    INSERT INTO novel_editions (id, novel_id, source, address, language, chapter_count, latest_number,
                                last_chapter_at, last_checked_at, created_at)
    SELECT n.id, n.id, coalesce(n.source, 'legacy'),
           CASE WHEN n.source = 'chikari' THEN '/novels/' || coalesce(n.source_slug, n.slug)
                ELSE coalesce(n.source_slug, n.slug, n.id::text) END, 'en',
           n.source_chapter_count, n.source_latest_number, n.source_last_chapter_at, n.last_synced_at,
           n.created_at AT TIME ZONE 'UTC'
      FROM novels n
     WHERE NOT EXISTS (SELECT FROM novel_editions e WHERE e.novel_id = n.id)
        ON CONFLICT DO NOTHING;

    IF FOUND THEN
        PERFORM setval(pg_get_serial_sequence('novel_editions', 'id'), (SELECT max(id) FROM novel_editions));
    END IF;
END
$$;

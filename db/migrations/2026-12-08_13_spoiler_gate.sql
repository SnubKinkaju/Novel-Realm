-- One gate veils what members wrote about a chapter wherever it shows, and each member chooses how far it goes.
BEGIN;

-- How far a member lets the spoiler gate go: by their reading, on every novel, or only on what is marked.
ALTER TABLE social_preference ADD COLUMN IF NOT EXISTS spoiler_mode varchar(8) NOT NULL DEFAULT 'READING'
    CHECK (spoiler_mode IN ('READING', 'ALWAYS', 'NEVER'));

-- The one gate of what a member wrote about a chapter: posts, quotes, profile comments, shares and excerpts. It opens to
-- the author and to whoever read that chapter or a later one of its novel. Otherwise an item its author marked as a
-- spoiler stays closed, and an unmarked one follows the viewer's mode: open on a novel they have not started
-- (READING), never open (ALWAYS), always open (NEVER). An item about no chapter is always open.
CREATE OR REPLACE FUNCTION spoiler_open(viewer bigint, author bigint, chapter bigint, marked boolean) RETURNS boolean
LANGUAGE sql STABLE AS $$
    SELECT chapter IS NULL OR viewer = author
        OR EXISTS (SELECT 1 FROM chapters place JOIN chapters later ON later.novel_id = place.novel_id
            AND later.chapter_number >= place.chapter_number
            JOIN chapter_progress progress ON progress.chapter_id = later.id AND progress.user_id = viewer
            WHERE place.id = chapter AND progress.is_read)
        OR (NOT marked AND CASE coalesce((SELECT spoiler_mode FROM social_preference WHERE user_id = viewer), 'READING')
            WHEN 'NEVER' THEN true
            WHEN 'READING' THEN NOT EXISTS (SELECT 1 FROM chapters place JOIN chapters started ON started.novel_id = place.novel_id
                JOIN chapter_progress progress ON progress.chapter_id = started.id AND progress.user_id = viewer
                WHERE place.id = chapter AND progress.is_read)
            ELSE false END)
$$;

COMMIT;

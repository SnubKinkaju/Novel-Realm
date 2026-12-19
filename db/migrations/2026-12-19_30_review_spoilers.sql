BEGIN;
SET LOCAL lock_timeout = '10s';

-- A caption or thread can outlive the review that originally protected it.
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT FROM pg_attribute WHERE attrelid = 'social_post'::regclass
            AND attname = 'review_gate' AND NOT attisdropped
    ) THEN
        ALTER TABLE social_post ADD COLUMN review_gate boolean NOT NULL DEFAULT false;
        -- Only legacy detachments lack the information needed to distinguish a rating from a written review.
        UPDATE social_post SET review_gate = true WHERE removed_attachment = 'REVIEW';
    END IF;
END
$$;

-- The author id and spoiler gate still control access to a discussion after its first message is gone.
-- Lock in the same order as a reply writer. A missing source only withdraws the attachment, not the caption.
CREATE OR REPLACE FUNCTION social_withdraw_post(target bigint, detach boolean) RETURNS void
LANGUAGE plpgsql AS $$
DECLARE
    original social_post%ROWTYPE;
    keep_caption boolean;
BEGIN
    SELECT * INTO original FROM social_post WHERE id = target AND deleted_at IS NULL FOR UPDATE;
    IF NOT FOUND THEN
        RETURN;
    END IF;
    keep_caption := detach AND nullif(btrim(original.body), '') IS NOT NULL;
    IF NOT keep_caption AND NOT EXISTS (SELECT 1 FROM social_reply WHERE post_id = target) THEN
        DELETE FROM social_post WHERE id = target;
        RETURN;
    END IF;

    UPDATE social_post SET
        kind = 'NOTE', removed_attachment = CASE WHEN detach THEN original.kind END,
        review_gate = original.review_gate OR EXISTS (
            SELECT 1 FROM review WHERE id = original.review_id AND (body IS NOT NULL OR original.body IS NOT NULL)
        ),
        is_spoiler = original.is_spoiler OR EXISTS (
            SELECT 1 FROM passage_annotation WHERE id = original.quote_id AND is_spoiler
        ),
        quote_id = NULL, review_id = NULL, rating = NULL,
        body = CASE WHEN keep_caption THEN original.body END,
        deleted_at = CASE WHEN NOT keep_caption THEN now() END
    WHERE id = target;
    UPDATE social_preference SET pinned_post_id = NULL WHERE user_id = original.author_id AND pinned_post_id = target;
    IF NOT keep_caption THEN
        DELETE FROM social_reaction WHERE post_id = target;
        UPDATE social_media SET post_id = NULL WHERE post_id = target;
        UPDATE social_post_receipt SET post_id = NULL WHERE post_id = target;
    END IF;
END
$$;

-- A review concerns the whole work. Reading separate parts in different editions never completes an edition.
CREATE OR REPLACE FUNCTION social_review_open(viewer bigint, work_id bigint, marked boolean) RETURNS boolean
LANGUAGE sql STABLE AS $$
    SELECT (NOT marked AND EXISTS (
        SELECT 1 FROM social_preference WHERE user_id = viewer AND spoiler_mode = 'NEVER'
    )) OR EXISTS (
        SELECT 1 FROM novel_editions edition
        JOIN member_novel mn ON mn.edition_id = edition.id AND mn.user_id = viewer
        JOIN chapters ch ON ch.edition_id = edition.id
        LEFT JOIN member_chapter mc ON mc.chapter_id = ch.id AND mc.member_novel_id = mn.id
            AND mc.user_id = viewer AND mc.read
        WHERE edition.novel_id = work_id
        GROUP BY edition.id HAVING bool_and(mc.id IS NOT NULL)
    )
$$;

COMMIT;

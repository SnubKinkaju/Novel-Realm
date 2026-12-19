-- Removing a contribution never deletes another reader's reply. Replace the old cascading foreign keys.
BEGIN;
SET LOCAL lock_timeout = '10s';

ALTER TABLE chapter_comment
    DROP CONSTRAINT IF EXISTS chapter_comment_parent_id_fkey,
    ADD CONSTRAINT chapter_comment_parent_id_fkey FOREIGN KEY (parent_id) REFERENCES chapter_comment(id);

ALTER TABLE passage_annotation
    ADD COLUMN IF NOT EXISTS deleted_at timestamp,
    DROP CONSTRAINT IF EXISTS passage_annotation_parent_id_fkey,
    ADD CONSTRAINT passage_annotation_parent_id_fkey FOREIGN KEY (parent_id) REFERENCES passage_annotation(id);

CREATE INDEX IF NOT EXISTS idx_notification_comment
    ON notification (comment_kind, comment_id) WHERE comment_id IS NOT NULL;

-- A reply is a target in its own right. A passage with an outdated anchor still has a live comment.
DELETE FROM notification n
WHERE n.comment_id IS NOT NULL AND (
    (n.comment_kind = 'CHAPTER_COMMENT' AND NOT EXISTS (
        SELECT 1 FROM chapter_comment c WHERE c.id = n.comment_id AND c.deleted_at IS NULL))
    OR (n.comment_kind = 'PASSAGE_COMMENT' AND NOT EXISTS (
        SELECT 1 FROM passage_annotation a WHERE a.id = n.comment_id AND a.kind = 'COMMENT' AND a.deleted_at IS NULL))
);

ALTER TABLE dm_message ADD COLUMN IF NOT EXISTS quote_spoiler boolean;
CREATE INDEX IF NOT EXISTS dm_message_quote ON dm_message (quote_id) WHERE quote_id IS NOT NULL;

ALTER TABLE social_post
    ADD COLUMN IF NOT EXISTS deleted_at timestamptz,
    ADD COLUMN IF NOT EXISTS removed_attachment varchar(16),
    DROP CONSTRAINT IF EXISTS social_post_quote_id_fkey,
    ADD CONSTRAINT social_post_quote_id_fkey FOREIGN KEY (quote_id) REFERENCES passage_annotation(id),
    DROP CONSTRAINT IF EXISTS social_post_review_id_fkey,
    ADD CONSTRAINT social_post_review_id_fkey FOREIGN KEY (review_id) REFERENCES review(id),
    DROP CONSTRAINT IF EXISTS social_post_removed_check,
    ADD CONSTRAINT social_post_removed_check CHECK (
        (removed_attachment IS NULL OR (kind = 'NOTE' AND removed_attachment IN ('REVIEW', 'QUOTE')))
        AND (deleted_at IS NULL OR (kind = 'NOTE' AND body IS NULL AND rating IS NULL)));

ALTER TABLE social_reply
    DROP CONSTRAINT IF EXISTS social_reply_post_id_fkey,
    ADD CONSTRAINT social_reply_post_id_fkey FOREIGN KEY (post_id) REFERENCES social_post(id);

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

-- A review may also be removed by a work merge. Handle every removal while the source and its spoiler flag exist.
CREATE OR REPLACE FUNCTION social_detach_source() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    IF TG_TABLE_NAME = 'review' THEN
        PERFORM social_withdraw_post(id, true) FROM social_post WHERE review_id = OLD.id;
    ELSE
        PERFORM social_withdraw_post(id, true) FROM social_post WHERE quote_id = OLD.id;
        UPDATE dm_message SET quote_spoiler = OLD.is_spoiler WHERE quote_id = OLD.id;
    END IF;
    RETURN OLD;
END
$$;

CREATE OR REPLACE TRIGGER social_detach_review BEFORE DELETE ON review
    FOR EACH ROW EXECUTE FUNCTION social_detach_source();
CREATE OR REPLACE TRIGGER social_detach_quote BEFORE DELETE ON passage_annotation
    FOR EACH ROW WHEN (OLD.kind = 'QUOTE') EXECUTE FUNCTION social_detach_source();

COMMIT;

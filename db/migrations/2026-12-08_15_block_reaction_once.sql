-- =====================================================================
--  One block reaction per reader, anchor and emoji, held by the database.
--
--  Since 2026-08-22_block_reactions_multi.sql dropped the unique index of
--  the single-emoji reactions, only the service kept a reader from storing
--  the same emoji twice on one paragraph, and it read then wrote without a
--  lock: two taps at once both found nothing and both inserted. Such a
--  duplicate counted twice and made every later toggle of that emoji fail
--  (a non-unique result), so the reader could no longer remove it.
--
--  The service now locks the reader and removes every matching row; this
--  migration deletes the duplicates already stored, keeping the oldest row
--  of each, then adds the partial unique index that refuses new ones.
--  Reactions stay multi-emoji: the emoji is part of the key, and so is the
--  block index, which keeps apart two paragraphs with the same text.
--
--  The emoji is compared without its presentation selectors (U+FE0E,
--  U+FE0F). Before 2026-12-06 the validator stored what the keyboard sent,
--  so a reader may hold both ❤ and ❤️ on one paragraph; the validator now
--  stores ❤️ only, and the service counts both forms as one reaction. Such
--  a pair is a duplicate too, and the index refuses it.
--
--  Idempotent, like every migration: the delete finds nothing the second
--  time, and the index is created only when missing.
-- =====================================================================

BEGIN;

DELETE FROM passage_annotation duplicate
 USING passage_annotation kept
 WHERE duplicate.kind = 'REACTION'
   AND kept.kind = 'REACTION'
   AND duplicate.chapter_id = kept.chapter_id
   AND duplicate.user_id = kept.user_id
   AND duplicate.block_index = kept.block_index
   AND duplicate.text_hash = kept.text_hash
   AND regexp_replace(duplicate.emoji, U&'[\FE0E\FE0F]', '', 'g')
     = regexp_replace(kept.emoji, U&'[\FE0E\FE0F]', '', 'g')
   AND duplicate.id > kept.id;

CREATE UNIQUE INDEX IF NOT EXISTS uq_passage_annotation_reaction_once
    ON passage_annotation (chapter_id, user_id, block_index, text_hash,
                           (regexp_replace(emoji, U&'[\FE0E\FE0F]', '', 'g')))
    WHERE kind = 'REACTION';

COMMIT;

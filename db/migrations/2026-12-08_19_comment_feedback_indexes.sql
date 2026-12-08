-- =====================================================================
--  The indexes of the comment mentions, reactions and votes, fitted to
--  their queries.
--
--  Each table had an index on (source_kind, source_id), which its unique
--  constraint already starts with: every write kept a second index the
--  planner never needs. None started with the user, so the frequent
--  reactions of a reader (GET /api/me/reactions/frequent) read the whole
--  of comment_reaction, and the ON DELETE CASCADE of a deleted account
--  read each table in full.
--
--  Idempotent, like every migration: the drops and creates are skipped
--  when there is nothing to do.
-- =====================================================================

BEGIN;

DROP INDEX IF EXISTS idx_comment_mention_source;
DROP INDEX IF EXISTS idx_comment_reaction_source;
DROP INDEX IF EXISTS idx_comment_vote_source;

CREATE INDEX IF NOT EXISTS idx_comment_mention_user
    ON comment_mention (mentioned_user_id);
CREATE INDEX IF NOT EXISTS idx_comment_reaction_user
    ON comment_reaction (user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_comment_vote_user
    ON comment_vote (user_id);

COMMIT;

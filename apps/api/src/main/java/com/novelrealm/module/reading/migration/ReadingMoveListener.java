package com.novelrealm.module.reading.migration;

import java.util.List;

import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.library.migration.LibraryEditionMovedEvent;
import com.novelrealm.module.library.migration.LibraryEditionMovedEvent.ChapterPair;

/**
 * Carries what a member read of each chapter of the map to its counterpart in the new edition, in the transaction of
 * the move: whether they read it, how far, when, and its bookmark. The history is that progress, so it follows. A
 * chapter the member had read in the new edition already stays read. When the old entry leaves the library, what was
 * carried leaves its chapters, so that nothing is counted twice; a copy keeps both. The chapter list view the member
 * chose for the old work becomes that of the new one, as Mihon copies the chapter flags.
 */
@Component
class ReadingMoveListener {

    private static final String PAIRS = "unnest(CAST(? AS bigint[]), CAST(? AS bigint[])) AS pair(from_id, to_id)";

    private static final String CARRY_PROGRESS = """
            INSERT INTO chapter_progress (user_id, chapter_id, is_read, scroll_position, read_at, last_opened_at,
                                          last_finished_at)
            SELECT p.user_id, pair.to_id, p.is_read, p.scroll_position, p.read_at, p.last_opened_at, p.last_finished_at
            FROM %s JOIN chapter_progress p ON p.chapter_id = pair.from_id AND p.user_id = ?
            ON CONFLICT (user_id, chapter_id) DO UPDATE SET is_read = chapter_progress.is_read OR EXCLUDED.is_read,
                read_at = greatest(chapter_progress.read_at, EXCLUDED.read_at),
                last_opened_at = greatest(chapter_progress.last_opened_at, EXCLUDED.last_opened_at),
                last_finished_at = greatest(chapter_progress.last_finished_at, EXCLUDED.last_finished_at)
            """.formatted(PAIRS);

    private static final String CARRY_BOOKMARKS = """
            INSERT INTO chapter_favorite (user_id, chapter_id, favorited_at)
            SELECT f.user_id, pair.to_id, f.favorited_at
            FROM %s JOIN chapter_favorite f ON f.chapter_id = pair.from_id AND f.user_id = ?
            ON CONFLICT DO NOTHING
            """.formatted(PAIRS);

    private static final List<String> LEAVE_THE_OLD_CHAPTERS = List.of(
            "DELETE FROM chapter_progress WHERE user_id = ? AND chapter_id = ANY(CAST(? AS bigint[]))",
            "DELETE FROM chapter_favorite WHERE user_id = ? AND chapter_id = ANY(CAST(? AS bigint[]))");

    private static final String COPY_THE_LIST_VIEW = """
            INSERT INTO chapter_list_view (user_id, novel_id, read_filter, bookmarked_only, sort_by, sort_direction,
                                           display_mode)
            SELECT user_id, ?, read_filter, bookmarked_only, sort_by, sort_direction, display_mode
            FROM chapter_list_view WHERE user_id = ? AND novel_id = ?
            ON CONFLICT ON CONSTRAINT chapter_list_view_scope_uq DO UPDATE SET read_filter = EXCLUDED.read_filter,
                bookmarked_only = EXCLUDED.bookmarked_only, sort_by = EXCLUDED.sort_by,
                sort_direction = EXCLUDED.sort_direction, display_mode = EXCLUDED.display_mode
            """;

    private final JdbcClient jdbc;

    ReadingMoveListener(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @EventListener
    @Transactional
    void onEditionMoved(LibraryEditionMovedEvent move) {
        if (move.readChapters() && !move.chapters().isEmpty()) {
            carry(move);
        }

        if (!move.toNovelId().equals(move.fromNovelId())) {
            jdbc.sql(COPY_THE_LIST_VIEW).params(move.toNovelId(), move.memberId(), move.fromNovelId()).update();
        }
    }

    private void carry(LibraryEditionMovedEvent move) {
        Long[] from = move.chapters().stream().map(ChapterPair::fromChapterId).toArray(Long[]::new);
        Long[] to = move.chapters().stream().map(ChapterPair::toChapterId).toArray(Long[]::new);

        List.of(CARRY_PROGRESS, CARRY_BOOKMARKS)
                .forEach(step -> jdbc.sql(step).params(from, to, move.memberId()).update());

        if (!move.keepsOld()) {
            LEAVE_THE_OLD_CHAPTERS.forEach(step -> jdbc.sql(step).params(move.memberId(), from).update());
        }
    }
}

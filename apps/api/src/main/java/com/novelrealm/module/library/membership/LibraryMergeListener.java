package com.novelrealm.module.library.membership;

import java.util.List;

import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.catalog.merge.WorksMergedEvent;

/**
 * Moves the libraries of the members of an absorbed work to the kept work, in the transaction of the merge. A member
 * who followed both keeps one entry: the one in whose edition they read more chapters, the kept work's on a tie, with
 * its edition, status and date. Their shelves then hold the kept work wherever they held either.
 */
@Component
class LibraryMergeListener {

    /** The chapters the member of the entry {@code %1$s} read in the edition of that entry. */
    private static final String READ_IN_EDITION = """
            (SELECT count(*) FROM chapter_progress p JOIN chapters c ON c.id = p.chapter_id
             WHERE p.user_id = %1$s.user_id AND c.edition_id = %1$s.edition_id AND p.is_read)""";

    private static final String KEEP_THE_FURTHER_ENTRY = """
            UPDATE library_entry kept SET edition_id = absorbed.edition_id, status = absorbed.status,
                   added_at = absorbed.added_at
            FROM library_entry absorbed
            WHERE kept.novel_id = :kept AND absorbed.novel_id = :absorbed AND absorbed.user_id = kept.user_id
              AND %s > %s
            """.formatted(READ_IN_EDITION.formatted("absorbed"), READ_IN_EDITION.formatted("kept"));

    private static final String DROP_THE_OTHER_ENTRY = """
            DELETE FROM library_entry absorbed USING library_entry kept
            WHERE absorbed.novel_id = :absorbed AND kept.novel_id = :kept AND kept.user_id = absorbed.user_id
            """;

    private static final String MOVE_THE_ENTRIES = "UPDATE library_entry SET novel_id = :kept WHERE novel_id = :absorbed";

    private static final String SHELVE_THE_KEPT_WORK = """
            INSERT INTO category_novel (category_id, novel_id, user_id)
            SELECT category_id, :kept, user_id FROM category_novel WHERE novel_id = :absorbed
            ON CONFLICT DO NOTHING
            """;

    private static final String UNSHELVE_THE_ABSORBED_WORK = "DELETE FROM category_novel WHERE novel_id = :absorbed";

    private static final List<String> STEPS = List.of(KEEP_THE_FURTHER_ENTRY, DROP_THE_OTHER_ENTRY, MOVE_THE_ENTRIES,
            SHELVE_THE_KEPT_WORK, UNSHELVE_THE_ABSORBED_WORK);

    private final JdbcClient jdbc;

    LibraryMergeListener(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @EventListener
    @Transactional
    void onWorksMerged(WorksMergedEvent merge) {
        STEPS.forEach(step -> jdbc.sql(step)
                .param("kept", merge.keptNovelId())
                .param("absorbed", merge.absorbedNovelId())
                .update());
    }
}

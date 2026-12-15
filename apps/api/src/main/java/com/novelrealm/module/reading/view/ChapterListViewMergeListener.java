package com.novelrealm.module.reading.view;

import java.util.List;

import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.catalog.merge.WorksMergedEvent;

/**
 * Moves the chapter list views the members chose for an absorbed work to the kept work, in the transaction of the
 * merge. A member who chose one for both keeps the kept work's.
 */
@Component
class ChapterListViewMergeListener {

    private static final String DROP_THE_ABSORBED_VIEW = """
            DELETE FROM chapter_list_view absorbed USING chapter_list_view kept
            WHERE absorbed.novel_id = :absorbed AND kept.novel_id = :kept AND kept.user_id = absorbed.user_id
            """;

    private static final String MOVE_THE_VIEWS =
            "UPDATE chapter_list_view SET novel_id = :kept WHERE novel_id = :absorbed";

    private static final List<String> STEPS = List.of(DROP_THE_ABSORBED_VIEW, MOVE_THE_VIEWS);

    private final JdbcClient jdbc;

    ChapterListViewMergeListener(JdbcClient jdbc) {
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

package com.novelrealm.module.review;

import java.util.List;

import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.catalog.merge.WorksMergedEvent;

/**
 * Moves the reviews of an absorbed work to the kept work, in the transaction of the merge. A member who reviewed both
 * keeps the review they wrote last, the kept work's on a tie. Its counterpart is detached from any feed discussion.
 */
@Component
class ReviewMergeListener {

    private static final String DROP_THE_OLDER_KEPT_REVIEW = """
            DELETE FROM review kept USING review absorbed
            WHERE kept.novel_id = :kept AND absorbed.novel_id = :absorbed AND absorbed.user_id = kept.user_id
              AND absorbed.updated_at > kept.updated_at
            """;

    private static final String DROP_THE_OTHER_ABSORBED_REVIEW = """
            DELETE FROM review absorbed USING review kept
            WHERE absorbed.novel_id = :absorbed AND kept.novel_id = :kept AND kept.user_id = absorbed.user_id
            """;

    private static final String MOVE_THE_REVIEWS = "UPDATE review SET novel_id = :kept WHERE novel_id = :absorbed";

    private static final List<String> STEPS =
            List.of(DROP_THE_OLDER_KEPT_REVIEW, DROP_THE_OTHER_ABSORBED_REVIEW, MOVE_THE_REVIEWS);

    private final JdbcClient jdbc;

    ReviewMergeListener(JdbcClient jdbc) {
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

package com.novelrealm.module.social.publication;

import java.util.List;

import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.catalog.merge.WorksMergedEvent;

/**
 * Moves the posts and the showcases about an absorbed work to the kept work, in the transaction of the merge. A member
 * who showcased both keeps the kept work at its place and loses the other place.
 */
@Component
class SocialMergeListener {

    private static final String DROP_THE_ABSORBED_SHOWCASE = """
            DELETE FROM social_showcase absorbed USING social_showcase kept
            WHERE absorbed.novel_id = :absorbed AND kept.novel_id = :kept AND kept.user_id = absorbed.user_id
            """;

    private static final String MOVE_THE_SHOWCASES =
            "UPDATE social_showcase SET novel_id = :kept WHERE novel_id = :absorbed";

    private static final String MOVE_THE_POSTS = "UPDATE social_post SET novel_id = :kept WHERE novel_id = :absorbed";

    private static final List<String> STEPS = List.of(DROP_THE_ABSORBED_SHOWCASE, MOVE_THE_SHOWCASES, MOVE_THE_POSTS);

    private final JdbcClient jdbc;

    SocialMergeListener(JdbcClient jdbc) {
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

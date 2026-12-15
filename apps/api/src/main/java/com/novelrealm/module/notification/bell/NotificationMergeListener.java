package com.novelrealm.module.notification.bell;

import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.catalog.merge.WorksMergedEvent;

/** Moves the notifications about an absorbed work to the kept work, in the transaction of the merge. */
@Component
class NotificationMergeListener {

    private static final String MOVE_THE_NOTIFICATIONS =
            "UPDATE notification SET novel_id = :kept WHERE novel_id = :absorbed";

    private final JdbcClient jdbc;

    NotificationMergeListener(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @EventListener
    @Transactional
    void onWorksMerged(WorksMergedEvent merge) {
        jdbc.sql(MOVE_THE_NOTIFICATIONS)
                .param("kept", merge.keptNovelId())
                .param("absorbed", merge.absorbedNovelId())
                .update();
    }
}

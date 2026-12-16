package com.novelrealm.module.social.member;

import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.sync.change.CategoryRetiredEvent;

/**
 * Keeps the shelves a member shares in step with their categories, in the transaction of the sync that changed them: a
 * deleted category is no longer shared, and one merged into the category of the same name passes its share to it.
 */
@Component
class SharedShelfListener {

    private final JdbcClient jdbc;

    SharedShelfListener(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @EventListener
    @Transactional
    void onCategoryRetired(CategoryRetiredEvent retired) {
        if (retired.keptId() != null) {
            jdbc.sql("""
                    INSERT INTO social_shared_shelf(user_id, shelf_id)
                    SELECT user_id, :kept FROM social_shared_shelf WHERE user_id = :user AND shelf_id = :retired
                    ON CONFLICT DO NOTHING
                    """).param("kept", retired.keptId()).param("user", retired.userId())
                    .param("retired", retired.categoryId()).update();
        }

        jdbc.sql("DELETE FROM social_shared_shelf WHERE user_id = ? AND shelf_id = ?")
                .params(retired.userId(), retired.categoryId()).update();
    }
}

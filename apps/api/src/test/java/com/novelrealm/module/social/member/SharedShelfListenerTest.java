package com.novelrealm.module.social.member;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

import com.novelrealm.PostgresContainerConfiguration;
import com.novelrealm.module.sync.change.CategoryRetiredEvent;
import com.novelrealm.module.sync.link.MemberReadingGateTest.MemberRows;

/** A shared shelf follows its category: gone with it when deleted, moved to the category it was merged into. */
@DataJpaTest
@Import(PostgresContainerConfiguration.class)
class SharedShelfListenerTest {

    @Autowired
    private JdbcClient jdbc;

    private SharedShelfListener listener;
    private long member;
    private long retired;
    private long kept;

    @BeforeEach
    void sharedShelf() {
        MemberRows rows = new MemberRows(jdbc);
        listener = new SharedShelfListener(jdbc);
        member = rows.member("shelf-owner");
        retired = rows.category(member, "Fantasy");
        kept = rows.category(member, "fantasy");
        jdbc.sql("INSERT INTO social_shared_shelf (user_id, shelf_id) VALUES (?, ?)").params(member, retired).update();
    }

    @Test
    void aDeletedCategoryIsNoLongerShared() {
        listener.onCategoryRetired(new CategoryRetiredEvent(member, retired, null));

        assertThat(shared()).isEmpty();
    }

    @Test
    void aCategoryMergedIntoAnotherPassesItsShareToItOnce() {
        jdbc.sql("INSERT INTO social_shared_shelf (user_id, shelf_id) VALUES (?, ?)").params(member, kept).update();

        listener.onCategoryRetired(new CategoryRetiredEvent(member, retired, kept));

        assertThat(shared()).containsExactly(kept);
    }

    @Test
    void aMergeOfACategoryNotSharedSharesNothing() {
        long other = new MemberRows(jdbc).category(member, "Other");

        listener.onCategoryRetired(new CategoryRetiredEvent(member, other, kept));

        assertThat(shared()).containsExactly(retired);
    }

    private List<Long> shared() {
        return jdbc.sql("SELECT shelf_id FROM social_shared_shelf WHERE user_id = ? ORDER BY shelf_id").param(member)
                .query((row, index) -> row.getLong(1)).list();
    }
}

package com.novelrealm.module.reading.view;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

import com.novelrealm.PostgresContainerConfiguration;
import com.novelrealm.module.catalog.merge.WorksMergedEvent;

@DataJpaTest
@Import({PostgresContainerConfiguration.class, ChapterListViewMergeListener.class})
class ChapterListViewMergeListenerTest {

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private ChapterListViewMergeListener listener;

    private long kept;
    private long absorbed;

    @BeforeEach
    void works() {
        kept = work("kept");
        absorbed = work("absorbed");
    }

    @Test
    void aMemberWhoChoseAViewForBothKeepsTheViewOfTheKeptWork() {
        long reader = member("both");
        view(reader, kept, "NUMBER");
        view(reader, absorbed, "TITLE");

        listener.onWorksMerged(new WorksMergedEvent(kept, absorbed));

        assertThat(viewsOf(reader)).containsExactly(Map.of("novel_id", kept, "sort_by", "NUMBER"));
    }

    @Test
    void theViewOfTheAbsorbedWorkAloneMovesAndTheViewOfEveryNovelStays() {
        long reader = member("alone");
        view(reader, absorbed, "TITLE");
        jdbc.sql("INSERT INTO chapter_list_view (user_id, novel_id, sort_by) VALUES (?, NULL, 'ADDED_AT')")
                .param(reader).update();

        listener.onWorksMerged(new WorksMergedEvent(kept, absorbed));

        assertThat(viewsOf(reader)).containsExactly(Map.of("novel_id", kept, "sort_by", "TITLE"));
        assertThat(jdbc.sql("SELECT count(*) FROM chapter_list_view WHERE user_id = ? AND novel_id IS NULL")
                .param(reader).query(Long.class).single()).isOne();
    }

    private List<Map<String, @Nullable Object>> viewsOf(long reader) {
        return jdbc.sql("SELECT novel_id, sort_by FROM chapter_list_view WHERE user_id = ? AND novel_id IS NOT NULL")
                .param(reader).query().listOfRows();
    }

    private void view(long reader, long work, String sortBy) {
        jdbc.sql("INSERT INTO chapter_list_view (user_id, novel_id, sort_by) VALUES (?, ?, ?)")
                .params(reader, work, sortBy).update();
    }

    private long member(String pseudo) {
        return jdbc.sql("""
                INSERT INTO users (pseudo, email, created_at, updated_at)
                VALUES (?, ? || '@merge.test', now(), now()) RETURNING id
                """).params(pseudo, pseudo).query(Long.class).single();
    }

    private long work(String slug) {
        return jdbc.sql("""
                INSERT INTO novels (slug, title, author, description, status, created_at, updated_at)
                VALUES (?, ?, 'Author', '', 'ONGOING', now(), now()) RETURNING id
                """).params(slug, slug).query(Long.class).single();
    }
}

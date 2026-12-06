package com.novelrealm.module.reading.updates;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.PostgresContainerConfiguration;

@SpringBootTest
@Import(PostgresContainerConfiguration.class)
@Transactional
class UpdatesServiceTest {

    private static final String EMAIL = "updates@example.test";

    private final JdbcClient jdbc;
    private final UpdatesService updates;

    private long reader;
    private long novel;

    @Autowired
    UpdatesServiceTest(JdbcClient jdbc, UpdatesService updates) {
        this.jdbc = jdbc;
        this.updates = updates;
    }

    @BeforeEach
    void makeLibrary() {
        reader = jdbc.sql("""
                INSERT INTO users (pseudo, email, created_at, updated_at) VALUES ('Reader', ?, now(), now()) RETURNING id
                """).param(EMAIL).query(Long.class).single();
        novel = jdbc.sql("""
                INSERT INTO novels (title, author, description, status, created_at, updated_at)
                VALUES ('Novel', 'Author', '', 'ONGOING', now(), now()) RETURNING id
                """).query(Long.class).single();
        jdbc.sql("""
                INSERT INTO library_entry (user_id, novel_id, status, added_at)
                VALUES (?, ?, 'READING', LOCALTIMESTAMP - INTERVAL '10 days')
                """).params(reader, novel).update();
    }

    @Test
    void listsOnlyTheChaptersPublishedAfterTheNovelJoinedTheLibraryNewestFirst() {
        chapter(1, "20 days");
        long second = chapter(2, "5 days");
        long third = chapter(3, "1 day");

        List<UpdateEntryResponse> found = updates.recentUpdates(EMAIL);

        assertThat(found).extracting(UpdateEntryResponse::chapterId).containsExactly(third, second);
    }

    @Test
    void carriesTheReadStateTheBookmarkAndThePositionOfTheReader() {
        long chapter = chapter(1, "1 day");
        jdbc.sql("""
                INSERT INTO chapter_progress (user_id, chapter_id, is_read, scroll_position, read_at)
                VALUES (?, ?, false, 40, now())
                """).params(reader, chapter).update();
        jdbc.sql("INSERT INTO chapter_favorite (user_id, chapter_id, favorited_at) VALUES (?, ?, now())")
                .params(reader, chapter).update();

        UpdateEntryResponse found = updates.recentUpdates(EMAIL).getFirst();

        assertThat(found.read()).isFalse();
        assertThat(found.bookmarked()).isTrue();
        assertThat(found.scrollPosition()).isEqualTo(40);
    }

    private long chapter(int number, String age) {
        return jdbc.sql("""
                INSERT INTO chapters (novel_id, chapter_number, title, content, created_at, updated_at)
                VALUES (?, ?, 'Chapter', 'Text', LOCALTIMESTAMP - CAST(? AS interval), now()) RETURNING id
                """).params(novel, number, age).query(Long.class).single();
    }
}

package com.novelrealm.module.catalog.curation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

import com.novelrealm.PostgresContainerConfiguration;
import com.novelrealm.module.catalog.chapter.ChapterIndexService;
import com.novelrealm.module.catalog.edition.EditionChapterService;
import com.novelrealm.module.catalog.edition.EditionNotFoundException;
import com.novelrealm.module.catalog.edition.EditionService;

@DataJpaTest
@Import({PostgresContainerConfiguration.class, UnconfirmedChapterService.class, EditionService.class,
        EditionChapterService.class, ChapterIndexService.class})
class UnconfirmedChapterServiceTest {

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private UnconfirmedChapterService unconfirmedChapters;

    @Test
    void removesTheChaptersOneMemberAloneVouchesForAndKeepsTheOthers() {
        long mallory = jdbc.sql("""
                INSERT INTO users (pseudo, email, created_at, updated_at)
                VALUES ('mallory', 'mallory@curation.test', now(), now()) RETURNING id
                """).query(Long.class).single();
        long novel = jdbc.sql("""
                INSERT INTO novels (title, author, description, status, created_at, updated_at)
                VALUES ('Saga', 'Author', '', 'ONGOING', now(), now()) RETURNING id
                """).query(Long.class).single();
        long edition = jdbc.sql("""
                INSERT INTO novel_editions (novel_id, source, address, language)
                VALUES (?, 'romans', '/roman/saga', 'fr') RETURNING id
                """).params(novel).query(Long.class).single();
        jdbc.sql("""
                INSERT INTO chapters (novel_id, edition_id, chapter_number, title, content, address, unconfirmed_by,
                                      created_at, updated_at)
                VALUES (:novel, :edition, 1, 'One', '', '/roman/saga/1', NULL, now(), now()),
                       (:novel, :edition, 2, 'Made up', '', '/roman/saga/2', :member, now(), now()),
                       (:novel, :edition, 3, 'Made up', '', '/roman/saga/3', :member, now(), now())
                """).param("novel", novel).param("edition", edition).param("member", mallory).update();

        UnconfirmedChapterPurgeResponse removed = unconfirmedChapters.remove(edition);
        UnconfirmedChapterPurgeResponse again = unconfirmedChapters.remove(edition);

        assertThat(removed).isEqualTo(new UnconfirmedChapterPurgeResponse(edition, 2));
        assertThat(again.removed()).isZero();
        assertThat(jdbc.sql("SELECT title FROM chapters WHERE edition_id = ?").params(edition)
                .query(String.class).list()).isEqualTo(List.of("One"));
    }

    @Test
    void failsForAnUnknownEdition() {
        assertThatThrownBy(() -> unconfirmedChapters.remove(-1L)).isInstanceOf(EditionNotFoundException.class);
    }
}

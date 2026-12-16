package com.novelrealm.module.sync.link;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

import com.novelrealm.PostgresContainerConfiguration;
import com.novelrealm.module.catalog.sheet.SheetStoredEvent;

/** A report that creates an edition or adds chapters links the members' rows that waited for them, and only those. */
@DataJpaTest
@Import(PostgresContainerConfiguration.class)
class SheetLinkListenerTest {

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private MemberLinkRepository links;

    private SheetLinkListener listener;
    private long reader;
    private long novel;
    private long edition;

    @BeforeEach
    void reportedEdition() {
        listener = new SheetLinkListener(links);
        reader = new MemberReadingGateTest.MemberRows(jdbc).member("linked-reader");
        jdbc.sql("INSERT INTO member_sync_state (user_id, last_seq) VALUES (?, 1)").param(reader).update();
        novel = jdbc.sql("""
                INSERT INTO novels (title, author, created_at, updated_at)
                VALUES ('Saga', 'Author', now(), now()) RETURNING id
                """).query(Long.class).single();
        edition = jdbc.sql("""
                INSERT INTO novel_editions (novel_id, source, address, language)
                VALUES (?, 'romans', '/roman/saga', 'fr') RETURNING id
                """).param(novel).query(Long.class).single();
    }

    @Test
    void aCreatedEditionLinksTheNovelsAtItsAddressAndTheAddedChaptersOfThem() {
        long waiting = memberNovel("romans", "/roman/saga");
        long elsewhere = memberNovel("romans", "/roman/other");
        memberChapter(waiting, "/roman/saga/1");
        memberChapter(waiting, "/roman/saga/2");
        long first = chapter(1, "/roman/saga/1");

        listener.onSheetStored(new SheetStoredEvent(novel, edition, "romans", "/roman/saga", true,
                Map.of("/roman/saga/1", first)));

        assertThat(editionOf(waiting)).isEqualTo(edition);
        assertThat(editionOf(elsewhere)).isNull();
        assertThat(jdbc.sql("SELECT address, chapter_id FROM member_chapter WHERE member_novel_id = ? ORDER BY address")
                .param(waiting).query((row, i) -> row.getString("address") + "=" + row.getObject("chapter_id"))
                .list()).containsExactly("/roman/saga/1=" + first, "/roman/saga/2=null");
    }

    @Test
    void chaptersAddedLaterLinkTheRowsOfTheEditionWithoutTouchingThoseAlreadyLinked() {
        long linked = memberNovel("romans", "/roman/saga");
        jdbc.sql("UPDATE member_novel SET edition_id = ? WHERE id = ?").params(edition, linked).update();
        long held = chapter(1, "/roman/saga/1");
        long added = chapter(2, "/roman/saga/2");
        memberChapter(linked, "/roman/saga/1");
        jdbc.sql("UPDATE member_chapter SET chapter_id = ? WHERE member_novel_id = ?").params(held, linked).update();
        memberChapter(linked, "/roman/saga/2");

        listener.onSheetStored(new SheetStoredEvent(novel, edition, "romans", "/roman/saga", false,
                Map.of("/roman/saga/1", added, "/roman/saga/2", added)));

        assertThat(jdbc.sql("SELECT chapter_id FROM member_chapter WHERE member_novel_id = ? ORDER BY address")
                .param(linked).query(Long.class).list()).containsExactly(held, added);
    }

    @Test
    void theLinkedRowsTakeTheNextSeqsOfTheirMemberSoThatItsOtherDevicesPullTheirIds() {
        long waiting = memberNovel("romans", "/roman/saga");
        memberChapter(waiting, "/roman/saga/1");
        memberChapter(waiting, "/roman/saga/2");

        listener.onSheetStored(new SheetStoredEvent(novel, edition, "romans", "/roman/saga", true,
                Map.of("/roman/saga/1", chapter(1, "/roman/saga/1"), "/roman/saga/2", chapter(2, "/roman/saga/2"))));

        assertThat(jdbc.sql("SELECT seq FROM member_novel WHERE id = ?").param(waiting).query(Long.class).single())
                .isEqualTo(2);
        assertThat(jdbc.sql("SELECT seq FROM member_chapter WHERE member_novel_id = ? ORDER BY seq").param(waiting)
                .query(Long.class).list()).containsExactly(3L, 4L);
        assertThat(jdbc.sql("SELECT last_seq FROM member_sync_state WHERE user_id = ?").param(reader)
                .query(Long.class).single()).isEqualTo(4);
    }

    private long memberNovel(String source, String address) {
        return jdbc.sql("""
                INSERT INTO member_novel (user_id, source, address, title, seq) VALUES (?, ?, ?, 'Saga', 1)
                RETURNING id
                """).params(reader, source, address).query(Long.class).single();
    }

    private void memberChapter(long memberNovel, String address) {
        jdbc.sql("""
                INSERT INTO member_chapter (member_novel_id, user_id, address, name, number, read, seq)
                VALUES (?, ?, ?, 'Chapter', 1, true, 1)
                """).params(memberNovel, reader, address).update();
    }

    private long chapter(int number, String address) {
        return jdbc.sql("""
                INSERT INTO chapters (novel_id, edition_id, chapter_number, title, address, created_at)
                VALUES (?, ?, ?, 'Chapter', ?, now()) RETURNING id
                """).params(novel, edition, number, address).query(Long.class).single();
    }

    private @Nullable Long editionOf(long memberNovel) {
        return jdbc.sql("SELECT edition_id FROM member_novel WHERE id = ?").param(memberNovel)
                .query((row, i) -> row.getObject("edition_id", Long.class)).list().getFirst();
    }
}

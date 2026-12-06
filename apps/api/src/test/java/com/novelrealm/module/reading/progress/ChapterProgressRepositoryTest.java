package com.novelrealm.module.reading.progress;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.time.LocalDate;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import com.novelrealm.PostgresContainerConfiguration;

@DataJpaTest
@Import(PostgresContainerConfiguration.class)
class ChapterProgressRepositoryTest {

    private static final PageRequest FIRST_PAGE = PageRequest.of(0, 10);

    @Autowired
    private TestEntityManager entities;

    @Autowired
    private ChapterProgressRepository progress;

    private ReadingRows rows;
    private long reader;
    private long zebra;
    private long apple;

    @BeforeEach
    void insertTwoNovels() {
        rows = new ReadingRows(entities.getEntityManager());
        reader = rows.reader("reader");
        zebra = rows.novel("Zebra");
        apple = rows.novel("Apple");
    }

    @Test
    void countsTheReadChaptersOfTheReaderPerNovel() {
        rows.progress(reader, rows.chapter(zebra, 1), true, "2026-01-01 10:00:00");
        rows.progress(reader, rows.chapter(zebra, 2), true, "2026-01-01 11:00:00");
        rows.progress(reader, rows.chapter(apple, 1), false, "2026-01-01 12:00:00");
        rows.progress(rows.reader("other"), rows.chapter(apple, 2), true, "2026-01-01 13:00:00");

        assertThat(progress.countReadPerNovel(reader))
                .extracting(
                        ChapterProgressRepository.NovelReadCount::getNovelId,
                        ChapterProgressRepository.NovelReadCount::getReadChapters)
                .containsExactly(tuple(zebra, 2L));
    }

    @Test
    void findsTheProgressOfTheReaderInOneNovel() {
        long zebraChapter = rows.chapter(zebra, 1);
        rows.progress(reader, zebraChapter, false, "2026-01-01 10:00:00");
        rows.progress(reader, rows.chapter(apple, 1), true, "2026-01-01 11:00:00");

        assertThat(progress.findInNovel(reader, zebra))
                .extracting(ChapterProgressEntity::getChapterId)
                .containsExactly(zebraChapter);
    }

    @Test
    void pagesTheHistoryWithTheLatestReadingFirst() {
        long first = rows.chapter(zebra, 1);
        long second = rows.chapter(apple, 1);
        long third = rows.chapter(apple, 2);
        rows.progress(reader, first, true, "2026-01-01 10:00:00");
        rows.progress(reader, second, true, "2026-01-03 10:00:00");
        rows.progress(reader, third, false, "2026-01-02 10:00:00");

        Page<ChapterProgressEntity> page = progress.findHistoryByDate(reader, null, PageRequest.of(0, 2));

        assertThat(page.getContent()).extracting(ChapterProgressEntity::getChapterId).containsExactly(second, third);
        assertThat(page.getTotalElements()).isEqualTo(3);
    }

    @Test
    void ordersTheHistoryByNovelTitleThenChapterNumber() {
        long zebraFirst = rows.chapter(zebra, 1);
        long appleSecond = rows.chapter(apple, 2);
        long appleFirst = rows.chapter(apple, 1);
        rows.progress(reader, zebraFirst, true, "2026-01-03 10:00:00");
        rows.progress(reader, appleSecond, true, "2026-01-02 10:00:00");
        rows.progress(reader, appleFirst, true, "2026-01-01 10:00:00");

        Page<ChapterProgressEntity> page = progress.findHistoryByNovel(reader, null, FIRST_PAGE);

        assertThat(page.getContent()).extracting(ChapterProgressEntity::getChapterId)
                .containsExactly(appleFirst, appleSecond, zebraFirst);
    }

    @Test
    void keepsOneNovelInTheHistoryWhenAsked() {
        rows.progress(reader, rows.chapter(zebra, 1), true, "2026-01-01 10:00:00");
        long appleChapter = rows.chapter(apple, 1);
        rows.progress(reader, appleChapter, true, "2026-01-02 10:00:00");

        Page<ChapterProgressEntity> page = progress.findHistoryByDate(reader, apple, FIRST_PAGE);

        assertThat(page.getContent()).extracting(ChapterProgressEntity::getChapterId).containsExactly(appleChapter);
        assertThat(page.getTotalElements()).isEqualTo(1);
    }

    @Test
    void keepsTheLatestReadingOfEachNovelWhenAsked() {
        long zebraFirst = rows.chapter(zebra, 1);
        long appleFirst = rows.chapter(apple, 1);
        long appleSecond = rows.chapter(apple, 2);
        rows.progress(reader, zebraFirst, true, "2026-01-01 10:00:00");
        rows.progress(reader, appleFirst, true, "2026-01-03 10:00:00");
        rows.progress(reader, appleSecond, false, "2026-01-02 10:00:00");
        rows.progress(rows.reader("other"), appleSecond, true, "2026-01-04 10:00:00");

        Page<ChapterProgressEntity> page = progress.findLatestHistoryByDate(reader, null, FIRST_PAGE);

        assertThat(page.getContent()).extracting(ChapterProgressEntity::getChapterId)
                .containsExactly(appleFirst, zebraFirst);
        assertThat(page.getTotalElements()).isEqualTo(2);
    }

    @Test
    void ordersTheLatestReadingsByNovelTitle() {
        long zebraFirst = rows.chapter(zebra, 1);
        long appleFirst = rows.chapter(apple, 1);
        long appleSecond = rows.chapter(apple, 2);
        rows.progress(reader, zebraFirst, true, "2026-01-03 10:00:00");
        rows.progress(reader, appleFirst, true, "2026-01-01 10:00:00");
        rows.progress(reader, appleSecond, true, "2026-01-02 10:00:00");

        Page<ChapterProgressEntity> page = progress.findLatestHistoryByNovel(reader, null, FIRST_PAGE);

        assertThat(page.getContent()).extracting(ChapterProgressEntity::getChapterId)
                .containsExactly(appleSecond, zebraFirst);
    }

    @Test
    void clearsTheHistoryOfOneNovelOnly() {
        rows.progress(reader, rows.chapter(zebra, 1), true, "2026-01-01 10:00:00");
        long appleChapter = rows.chapter(apple, 1);
        rows.progress(reader, appleChapter, true, "2026-01-02 10:00:00");

        int deleted = progress.deleteInNovel(reader, zebra);

        assertThat(deleted).isEqualTo(1);
        assertThat(progress.findAll()).extracting(ChapterProgressEntity::getChapterId).containsExactly(appleChapter);
    }

    @Test
    void clearsTheWholeHistoryOfTheReaderOnly() {
        rows.progress(reader, rows.chapter(zebra, 1), true, "2026-01-01 10:00:00");
        rows.progress(reader, rows.chapter(apple, 1), false, "2026-01-02 10:00:00");
        long otherChapter = rows.chapter(apple, 2);
        rows.progress(rows.reader("other"), otherChapter, true, "2026-01-03 10:00:00");

        int deleted = progress.deleteByUserId(reader);

        assertThat(deleted).isEqualTo(2);
        assertThat(progress.findAll()).extracting(ChapterProgressEntity::getChapterId).containsExactly(otherChapter);
    }

    @Test
    void listsEachReadingDayOnce() {
        rows.progress(reader, rows.chapter(zebra, 1), true, "2026-01-01 10:00:00");
        rows.progress(reader, rows.chapter(zebra, 2), true, "2026-01-01 22:00:00");
        rows.progress(reader, rows.chapter(apple, 1), false, "2026-01-03 08:00:00");

        assertThat(progress.findActivityDates(reader))
                .containsExactlyInAnyOrder(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 3));
    }

    private record ReadingRows(EntityManager entityManager) {

        long reader(String pseudo) {
            return insert("""
                    INSERT INTO users (pseudo, email, provider, created_at, updated_at)
                    VALUES (:name, :name || '@example.com', 'LOCAL', now(), now()) RETURNING id
                    """, pseudo);
        }

        long novel(String title) {
            return insert("""
                    INSERT INTO novels (slug, title, author, description, status, created_at, updated_at)
                    VALUES (lower(:name), :name, 'Author', 'Description', 'ONGOING', now(), now()) RETURNING id
                    """, title);
        }

        long chapter(long novelId, int number) {
            return ((Number) entityManager.createNativeQuery("""
                            INSERT INTO chapters (novel_id, chapter_number, title, content, created_at, updated_at)
                            VALUES (:novelId, :number, 'Chapter', 'Text', now(), now()) RETURNING id
                            """)
                    .setParameter("novelId", novelId)
                    .setParameter("number", number)
                    .getSingleResult()).longValue();
        }

        void progress(long userId, long chapterId, boolean read, String readAt) {
            entityManager.createNativeQuery("""
                            INSERT INTO chapter_progress (user_id, chapter_id, is_read, scroll_position, read_at)
                            VALUES (:userId, :chapterId, :read, 0, CAST(:readAt AS timestamp))
                            """)
                    .setParameter("userId", userId)
                    .setParameter("chapterId", chapterId)
                    .setParameter("read", read)
                    .setParameter("readAt", readAt)
                    .executeUpdate();
        }

        private long insert(String statement, String name) {
            return ((Number) entityManager.createNativeQuery(statement)
                    .setParameter("name", name)
                    .getSingleResult()).longValue();
        }
    }
}

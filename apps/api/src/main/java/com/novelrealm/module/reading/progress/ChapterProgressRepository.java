package com.novelrealm.module.reading.progress;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * The novel of a chapter lives in the catalog's {@code chapters} table: the queries that filter or count by novel
 * read it in SQL. In the history, a null {@code novelId} keeps every novel.
 */
interface ChapterProgressRepository extends JpaRepository<ChapterProgressEntity, ChapterProgressId> {

    String HISTORY_FROM = """
            FROM chapter_progress progress
            JOIN chapters chapter ON chapter.id = progress.chapter_id
            JOIN novels novel ON novel.id = chapter.novel_id
            WHERE progress.user_id = :userId
              AND (CAST(:novelId AS BIGINT) IS NULL OR chapter.novel_id = :novelId)
            """;

    String HISTORY_COUNT = "SELECT COUNT(*) " + HISTORY_FROM;

    /** One row per novel: its latest reading, the chapter id breaking the ties as in the whole history. */
    String LATEST_FROM = HISTORY_FROM + """
              AND progress.chapter_id IN (
                SELECT DISTINCT ON (latest_chapter.novel_id) latest.chapter_id
                FROM chapter_progress latest
                JOIN chapters latest_chapter ON latest_chapter.id = latest.chapter_id
                WHERE latest.user_id = :userId
                ORDER BY latest_chapter.novel_id, latest.read_at DESC, latest.chapter_id DESC)
            """;

    String LATEST_COUNT = "SELECT COUNT(*) " + LATEST_FROM;

    Optional<ChapterProgressEntity> findByUserIdAndChapterId(Long userId, Long chapterId);

    List<ChapterProgressEntity> findByUserIdAndChapterIdIn(Long userId, Collection<Long> chapterIds);

    long countByUserIdAndReadTrue(Long userId);

    /** The calendar days the reader read on: each chapter counts on the day of its latest activity. */
    @Query(value = "SELECT DISTINCT CAST(read_at AS date) FROM chapter_progress WHERE user_id = :userId",
            nativeQuery = true)
    List<LocalDate> findActivityDates(@Param("userId") Long userId);

    @Query(value = """
            SELECT progress.* FROM chapter_progress progress
            JOIN chapters chapter ON chapter.id = progress.chapter_id
            WHERE progress.user_id = :userId AND chapter.novel_id = :novelId
            """, nativeQuery = true)
    List<ChapterProgressEntity> findInNovel(@Param("userId") Long userId, @Param("novelId") Long novelId);

    /**
     * Every novel with chapters, counted in the edition the reader follows it through, else in its default edition, the
     * edition a merge brought in last: the chapters of another edition of the work are neither in the total nor read.
     */
    @Query(value = """
            WITH followed AS (
                SELECT DISTINCT ON (edition.novel_id) edition.novel_id,
                       coalesce(entry.edition_id, edition.id) AS edition_id
                FROM novel_editions edition
                LEFT JOIN library_entry entry ON entry.novel_id = edition.novel_id AND entry.user_id = :userId
                ORDER BY edition.novel_id, edition.merged_at ASC NULLS FIRST, edition.id)
            SELECT followed.novel_id AS "novelId", COUNT(*) AS "totalChapters",
                   COUNT(progress.chapter_id) AS "readChapters"
            FROM followed
            JOIN chapters chapter ON chapter.edition_id = followed.edition_id
            LEFT JOIN chapter_progress progress
                   ON progress.chapter_id = chapter.id AND progress.user_id = :userId AND progress.is_read
            GROUP BY followed.novel_id
            ORDER BY followed.novel_id
            """, nativeQuery = true)
    List<NovelChapterCount> countChaptersPerNovel(@Param("userId") Long userId);

    /** The latest reading first; the chapter id breaks the ties so that the pages stay stable. */
    @Query(value = "SELECT progress.* " + HISTORY_FROM + " ORDER BY progress.read_at DESC, progress.chapter_id DESC",
            countQuery = HISTORY_COUNT, nativeQuery = true)
    Page<ChapterProgressEntity> findHistoryByDate(
            @Param("userId") Long userId, @Param("novelId") @Nullable Long novelId, Pageable pageable);

    @Query(value = "SELECT progress.* " + HISTORY_FROM + " ORDER BY novel.title ASC, chapter.chapter_number ASC",
            countQuery = HISTORY_COUNT, nativeQuery = true)
    Page<ChapterProgressEntity> findHistoryByNovel(
            @Param("userId") Long userId, @Param("novelId") @Nullable Long novelId, Pageable pageable);

    @Query(value = "SELECT progress.* " + LATEST_FROM + " ORDER BY progress.read_at DESC, progress.chapter_id DESC",
            countQuery = LATEST_COUNT, nativeQuery = true)
    Page<ChapterProgressEntity> findLatestHistoryByDate(
            @Param("userId") Long userId, @Param("novelId") @Nullable Long novelId, Pageable pageable);

    @Query(value = "SELECT progress.* " + LATEST_FROM + " ORDER BY novel.title ASC, chapter.chapter_number ASC",
            countQuery = LATEST_COUNT, nativeQuery = true)
    Page<ChapterProgressEntity> findLatestHistoryByNovel(
            @Param("userId") Long userId, @Param("novelId") @Nullable Long novelId, Pageable pageable);

    @Modifying
    @Query("delete from ChapterProgressEntity progress where progress.userId = :userId")
    int deleteByUserId(@Param("userId") Long userId);

    @Modifying
    @Query(value = """
            DELETE FROM chapter_progress
            WHERE user_id = :userId
              AND chapter_id IN (SELECT id FROM chapters WHERE novel_id = :novelId)
            """, nativeQuery = true)
    int deleteInNovel(@Param("userId") Long userId, @Param("novelId") Long novelId);

    interface NovelChapterCount {
        Long getNovelId();

        long getTotalChapters();

        long getReadChapters();
    }
}

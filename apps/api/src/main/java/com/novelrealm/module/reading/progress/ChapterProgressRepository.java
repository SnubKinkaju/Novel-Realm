package com.novelrealm.module.reading.progress;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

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

    @Query(value = """
            SELECT chapter.novel_id AS "novelId", COUNT(*) AS "readChapters"
            FROM chapter_progress progress
            JOIN chapters chapter ON chapter.id = progress.chapter_id
            WHERE progress.user_id = :userId AND progress.is_read
            GROUP BY chapter.novel_id
            """, nativeQuery = true)
    List<NovelReadCount> countReadPerNovel(@Param("userId") Long userId);

    /** The latest reading first; the chapter id breaks the ties so that the pages stay stable. */
    @Query(value = "SELECT progress.* " + HISTORY_FROM + " ORDER BY progress.read_at DESC, progress.chapter_id DESC",
            countQuery = HISTORY_COUNT, nativeQuery = true)
    Page<ChapterProgressEntity> findHistoryByDate(
            @Param("userId") Long userId, @Param("novelId") Long novelId, Pageable pageable);

    @Query(value = "SELECT progress.* " + HISTORY_FROM + " ORDER BY novel.title ASC, chapter.chapter_number ASC",
            countQuery = HISTORY_COUNT, nativeQuery = true)
    Page<ChapterProgressEntity> findHistoryByNovel(
            @Param("userId") Long userId, @Param("novelId") Long novelId, Pageable pageable);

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

    interface NovelReadCount {
        Long getNovelId();

        long getReadChapters();
    }
}

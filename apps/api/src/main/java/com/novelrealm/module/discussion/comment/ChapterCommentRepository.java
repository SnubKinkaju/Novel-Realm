package com.novelrealm.module.discussion.comment;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChapterCommentRepository extends JpaRepository<ChapterCommentEntity, Long> {

    /** The roots of the threads of a chapter; a deleted root stays only while it has live replies, as a tombstone. */
    String THREAD_ROOTS = """
            from ChapterCommentEntity c
            where c.chapterId = :chapterId
              and c.parent is null
              and (c.deletedAt is null
                   or exists (select r from ChapterCommentEntity r
                              where r.parent = c and r.deletedAt is null))
            """;

    @Query(value = "select c " + THREAD_ROOTS + " order by c.createdAt desc",
            countQuery = "select count(c) " + THREAD_ROOTS)
    Page<ChapterCommentEntity> findRootsRecent(@Param("chapterId") Long chapterId, Pageable pageable);

    @Query(value = "select c " + THREAD_ROOTS + """
             order by (select count(r2) from ChapterCommentEntity r2
                       where r2.parent = c and r2.deletedAt is null) desc,
                      c.createdAt desc
            """,
            countQuery = "select count(c) " + THREAD_ROOTS)
    Page<ChapterCommentEntity> findRootsDiscussed(@Param("chapterId") Long chapterId, Pageable pageable);

    /** The live replies of the threads of a page, oldest first. */
    @Query("""
            select c from ChapterCommentEntity c
            where c.parent.id in :parentIds
              and c.deletedAt is null
            order by c.createdAt asc
            """)
    List<ChapterCommentEntity> findRepliesOf(@Param("parentIds") Collection<Long> parentIds);

    /** The ids of the live replies of a thread, read without loading them: a reply the session holds would refuse the
     * deletion of its root at flush, before the database cascade could remove it. */
    @Query("select c.id from ChapterCommentEntity c where c.parent.id = :parentId and c.deletedAt is null")
    List<Long> findLiveReplyIdsOf(@Param("parentId") Long parentId);

    long countByChapterIdAndDeletedAtIsNull(Long chapterId);

    /** The live messages of each of these chapters; a chapter without message has no row. */
    @Query("""
            select c.chapterId as chapterId, count(c) as count
            from ChapterCommentEntity c
            where c.chapterId in :chapterIds
              and c.deletedAt is null
            group by c.chapterId
            """)
    List<ChapterCommentCount> countByChapters(@Param("chapterIds") Collection<Long> chapterIds);

    @Query("""
            select c.userId from ChapterCommentEntity c
            where c.chapterId = :chapterId
              and c.deletedAt is null
            group by c.userId
            order by max(c.createdAt) desc
            """)
    List<Long> findCommenterIds(@Param("chapterId") Long chapterId, Pageable pageable);

    boolean existsByUserIdAndCreatedAtAfter(Long userId, Instant since);

    List<ChapterCommentEntity> findByUserIdAndDeletedAtIsNullOrderByCreatedAtDesc(Long userId, Pageable pageable);

    long countByUserIdAndDeletedAtIsNull(Long userId);

    interface ChapterCommentCount {
        Long getChapterId();

        long getCount();
    }
}

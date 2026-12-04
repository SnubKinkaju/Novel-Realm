package com.novelrealm.module.notification.bell;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface NotificationRepository extends JpaRepository<NotificationEntity, Long> {

    @Query("""
            select x from NotificationEntity x
            where x.userId = :userId
              and x.seq > :after
              and (:unreadOnly = false or x.read = false)
            order by x.seq desc
            """)
    Page<NotificationEntity> findForUser(
            @Param("userId") Long userId,
            @Param("after") long after,
            @Param("unreadOnly") boolean unreadOnly,
            Pageable pageable);

    long countByUserIdAndReadFalse(Long userId);

    Optional<NotificationEntity> findByIdAndUserId(Long id, Long userId);

    @Modifying(clearAutomatically = true)
    @Query("update NotificationEntity x set x.read = true where x.userId = :userId and x.read = false")
    int markAllRead(@Param("userId") Long userId);

    /** Read in SQL from the catalog table: the chapter of the catalog loads the whole text of the chapter. */
    @Query(value = """
            SELECT c.id AS "id", c.chapter_number AS "chapterNumber", c.title AS "title"
            FROM chapters c
            WHERE c.id IN (:chapterIds)
            """,
            nativeQuery = true)
    List<ChapterTitleProjection> findChapterTitles(@Param("chapterIds") Collection<Long> chapterIds);

    interface ChapterTitleProjection {
        Long getId();

        Integer getChapterNumber();

        String getTitle();
    }
}

package com.novelrealm.module.catalog.chapter;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface ChapterRepository extends JpaRepository<ChapterEntity, Long> {

    @Query("select new com.novelrealm.module.catalog.chapter.ChapterResponse(c.id, c.novelId, c.chapterNumber, c.title, c.createdAt) "
            + "from ChapterEntity c where c.novelId = :novel order by c.chapterNumber, c.id")
    List<ChapterResponse> summaries(@Param("novel") long novelId);

    @Query("select new com.novelrealm.module.catalog.chapter.ChapterResponse(c.id, c.novelId, c.chapterNumber, c.title, c.createdAt) "
            + "from ChapterEntity c where c.id = :id")
    Optional<ChapterResponse> findSummaryById(@Param("id") Long id);

    @Query("select new com.novelrealm.module.catalog.chapter.ChapterResponse(c.id, c.novelId, c.chapterNumber, c.title, c.createdAt) "
            + "from ChapterEntity c where c.id in :ids")
    List<ChapterResponse> findSummariesByIdIn(@Param("ids") Collection<Long> ids);

    @Query(value = "SELECT id FROM chapters WHERE novel_id = :novel AND id = ANY(CAST(:ids AS bigint[])) ORDER BY id FOR KEY SHARE",
            nativeQuery = true)
    List<Long> lockIdsInNovel(@Param("novel") long novelId, @Param("ids") Long[] ids);

    @Query("select coalesce(max(c.chapterNumber), 0) from ChapterEntity c where c.novelId = :novelId")
    int findMaxChapterNumber(@Param("novelId") Long novelId);

    boolean existsByNovelIdAndChapterNumber(Long novelId, Integer chapterNumber);

    long countByNovelId(Long novelId);

    @Query("select c.id from ChapterEntity c where c.novelId = :novelId and c.chapterNumber = :chapterNumber")
    Optional<Long> findIdByNovelIdAndChapterNumber(
            @Param("novelId") Long novelId, @Param("chapterNumber") Integer chapterNumber);

    /** The numbers alone, so that listing the chapters of a novel does not load their text. */
    @Query("select c.chapterNumber from ChapterEntity c where c.novelId = :novelId")
    List<Integer> findChapterNumbersByNovelId(@Param("novelId") Long novelId);

    @Query("select new com.novelrealm.module.catalog.chapter.NovelChapterCountProjection(c.novelId, count(c)) "
            + "from ChapterEntity c group by c.novelId")
    List<NovelChapterCountProjection> countChaptersPerNovel();

    @Query("select c.id as id, c.content as content from ChapterEntity c where c.id in :ids")
    List<ContentProjection> findContentByIdIn(@Param("ids") Collection<Long> ids);

    interface ContentProjection {
        Long getId();

        String getContent();
    }
}

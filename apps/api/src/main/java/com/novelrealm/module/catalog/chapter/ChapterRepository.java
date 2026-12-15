package com.novelrealm.module.catalog.chapter;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface ChapterRepository extends JpaRepository<ChapterEntity, Long> {

    String SUMMARIES = "select new com.novelrealm.module.catalog.chapter.ChapterResponse(c.id, c.novelId, c.editionId, "
            + "c.chapterNumber, c.title, c.address, c.createdAt, c.publishedAt) from ChapterEntity c ";

    /** In reading order: by the number at the source, which may have decimals, else by the ordinal of the edition. */
    @Query(SUMMARIES + "where c.novelId = :novel "
            + "order by coalesce(c.sourceNumber, c.chapterNumber), c.chapterNumber, c.id")
    List<ChapterResponse> summaries(@Param("novel") long novelId);

    @Query(SUMMARIES + "where c.id = :id")
    Optional<ChapterResponse> findSummaryById(@Param("id") Long id);

    @Query(SUMMARIES + "where c.id in :ids")
    List<ChapterResponse> findSummariesByIdIn(@Param("ids") Collection<Long> ids);

    @Query(value = "SELECT id FROM chapters WHERE novel_id = :novel AND id = ANY(CAST(:ids AS bigint[])) ORDER BY id FOR KEY SHARE",
            nativeQuery = true)
    List<Long> lockIdsInNovel(@Param("novel") long novelId, @Param("ids") Long[] ids);

    @Query("select coalesce(max(c.chapterNumber), 0) from ChapterEntity c where c.editionId = :editionId")
    int findMaxChapterNumber(@Param("editionId") Long editionId);

    boolean existsByEditionIdAndChapterNumber(Long editionId, Integer chapterNumber);

    long countByEditionId(Long editionId);

    /** Whether the edition holds a chapter without text: a report stores its chapters so, the ingestion never does. */
    @Query(value = "SELECT EXISTS (SELECT 1 FROM chapters WHERE edition_id = :editionId AND content = '')",
            nativeQuery = true)
    boolean holdsTextless(@Param("editionId") Long editionId);

    @Query(SUMMARIES + "where c.editionId = :editionId and c.chapterNumber = :chapterNumber")
    Optional<ChapterResponse> findSummaryByEditionIdAndChapterNumber(
            @Param("editionId") Long editionId, @Param("chapterNumber") Integer chapterNumber);

    /** The numbers alone, so that listing the chapters of an edition does not load their text. */
    @Query("select c.chapterNumber from ChapterEntity c where c.editionId = :editionId")
    List<Integer> findChapterNumbersByEditionId(@Param("editionId") Long editionId);

    /** The chapters of the absorbed work follow its editions to the kept work. */
    @Modifying
    @Query("update ChapterEntity c set c.novelId = :kept where c.novelId = :absorbed")
    int moveToWork(@Param("absorbed") Long absorbedNovelId, @Param("kept") Long keptNovelId);

    @Query("select c.id as id, c.content as content from ChapterEntity c where c.id in :ids")
    List<ContentProjection> findContentByIdIn(@Param("ids") Collection<Long> ids);

    interface ContentProjection {
        Long getId();

        String getContent();
    }
}

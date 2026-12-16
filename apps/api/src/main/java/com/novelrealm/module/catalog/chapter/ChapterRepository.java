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
    String READING_ORDER = "order by coalesce(c.sourceNumber, c.chapterNumber), c.chapterNumber, c.id";

    @Query(SUMMARIES + "where c.novelId = :novel " + READING_ORDER)
    List<ChapterResponse> summaries(@Param("novel") long novelId);

    @Query(SUMMARIES + "where c.id = :id")
    Optional<ChapterResponse> findSummaryById(@Param("id") Long id);

    @Query(SUMMARIES + "where c.id in :ids")
    List<ChapterResponse> findSummariesByIdIn(@Param("ids") Collection<Long> ids);

    /** The chapters of the absorbed work follow its editions to the kept work. */
    @Modifying
    @Query("update ChapterEntity c set c.novelId = :kept where c.novelId = :absorbed")
    int moveToWork(@Param("absorbed") Long absorbedNovelId, @Param("kept") Long keptNovelId);
}

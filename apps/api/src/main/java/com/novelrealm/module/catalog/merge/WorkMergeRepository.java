package com.novelrealm.module.catalog.merge;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface WorkMergeRepository extends JpaRepository<WorkMergeEntity, Long> {

    @Modifying
    @Query(value = """
            WITH editions AS (UPDATE novel_editions SET reported_by = NULL WHERE reported_by = :user),
                 reports AS (UPDATE chapters SET reported_by = NULL WHERE reported_by = :user)
            UPDATE work_merge SET merged_by = NULL WHERE merged_by = :user
            """, nativeQuery = true)
    void clearAttribution(@Param("user") long userId);

    Optional<WorkMergeEntity> findByAbsorbedNovelId(Long absorbedNovelId);

    /**
     * The work at the end of the merges an absorbed id went through, the kept work of one merge being absorbed by the
     * next; none for an id no merge absorbed. A work absorbed cannot absorb, so the merges hold no loop.
     */
    @Query(value = """
            WITH RECURSIVE chain(novel_id, depth) AS (
                SELECT kept_novel_id, 1 FROM work_merge WHERE absorbed_novel_id = :novelId
                UNION ALL
                SELECT merge.kept_novel_id, chain.depth + 1
                FROM work_merge merge JOIN chain ON merge.absorbed_novel_id = chain.novel_id)
            SELECT novel_id FROM chain ORDER BY depth DESC LIMIT 1
            """, nativeQuery = true)
    Optional<Long> findCurrentWorkOf(@Param("novelId") Long novelId);
}

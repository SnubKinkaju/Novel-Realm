package com.novelrealm.module.sync.link;

import java.util.List;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.novelrealm.module.sync.exchange.SyncResponse.SyncWorkMerge;
import com.novelrealm.module.sync.merge.MemberSyncStateEntity;

/** The merges of works by the administrators, in the order they were made, which a device follows by their id. */
public interface MergedWorkRepository extends Repository<MemberSyncStateEntity, Long> {

    @Query(value = """
            SELECT id AS id, absorbed_novel_id AS absorbed, kept_novel_id AS kept FROM work_merge
            WHERE id > :after ORDER BY id LIMIT :limit
            """, nativeQuery = true)
    List<MergeRow> findAfter(@Param("after") long mergeId, @Param("limit") int limit);

    /** The id of the latest merge, 0 before the first. */
    @Query(value = "SELECT coalesce(max(id), 0) FROM work_merge", nativeQuery = true)
    long lastId();

    /** The merges past this one, the oldest first. */
    default List<MergeEntry> after(long mergeId, int limit) {
        return findAfter(mergeId, limit).stream()
                .map(row -> new MergeEntry(row.getId(), new SyncWorkMerge(row.getAbsorbed(), row.getKept()))).toList();
    }

    /** A merge and its place among the merges. */
    record MergeEntry(long id, SyncWorkMerge merge) {}

    /** A merge as its row holds it. */
    interface MergeRow {
        Long getId();

        Long getAbsorbed();

        Long getKept();
    }
}

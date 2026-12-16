package com.novelrealm.module.sync.category;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.novelrealm.module.sync.merge.MemberSyncStateEntity;
import com.novelrealm.module.sync.merge.SyncMergeService.Scope;

/**
 * The memberships of the members' novels in their categories, read and written a batch at a time: the arrays of a
 * statement give one membership per index.
 */
public interface MembershipRepository extends Repository<MemberSyncStateEntity, Long> {

    /** The columns of a membership {@link MembershipRow} reads. */
    String SELECT_MEMBERSHIP = """
            SELECT m.member_novel_id AS novelRowId, m.category_id AS categoryId, c.uuid AS categoryUuid,
                   m.member AS member, m.changed_at AS changedAt, m.changed_by AS changedBy, m.seq AS seq
            FROM member_novel_category m JOIN member_category c ON c.id = m.category_id
            """;

    @Query(value = SELECT_MEMBERSHIP + "WHERE m.member_novel_id = ANY (CAST(:novels AS bigint[])) AND m.seq <= :upTo",
            nativeQuery = true)
    List<MembershipRow> findRowsOfNovels(@Param("novels") Long[] novelRowIds, @Param("upTo") long upTo);

    @Query(value = SELECT_MEMBERSHIP
            + "WHERE m.user_id = :user AND m.seq > :after AND m.seq <= :upTo ORDER BY m.seq LIMIT :limit",
            nativeQuery = true)
    List<MembershipRow> findChangedRows(@Param("user") long userId, @Param("after") long after,
            @Param("upTo") long upTo, @Param("limit") int limit);

    @Modifying
    @Query(value = """
            INSERT INTO member_novel_category (member_novel_id, category_id, user_id, member, changed_at, changed_by,
                                               seq)
            SELECT row.novel, row.category, :user, row.member, row.changed_at, row.changed_by, row.seq
            FROM unnest(CAST(:novels AS bigint[]), CAST(:categories AS bigint[]), CAST(:members AS boolean[]),
                        CAST(:changedAts AS bigint[]), CAST(:changedBy AS uuid[]), CAST(:seqs AS bigint[]))
                 AS row(novel, category, member, changed_at, changed_by, seq)
            ON CONFLICT (member_novel_id, category_id) DO UPDATE SET
                member = EXCLUDED.member, changed_at = EXCLUDED.changed_at, changed_by = EXCLUDED.changed_by,
                seq = EXCLUDED.seq
            """, nativeQuery = true)
    void upsertRows(@Param("user") long userId, @Param("novels") Long[] novels, @Param("categories") Long[] categories,
            @Param("members") Boolean[] members, @Param("changedAts") Long[] changedAts,
            @Param("changedBy") String[] changedBy, @Param("seqs") Long[] seqs);

    /**
     * Moves the memberships of one category onto another, each taking the next seq, and answers those seqs; where the
     * novel already has a membership in the kept category, the later change stays.
     */
    @Query(value = """
            INSERT INTO member_novel_category (member_novel_id, category_id, user_id, member, changed_at, changed_by,
                                               seq)
            SELECT member_novel_id, :kept, user_id, member, changed_at, changed_by,
                   :lastSeq + row_number() OVER (ORDER BY member_novel_id)
            FROM member_novel_category WHERE category_id = :absorbed
            ON CONFLICT (member_novel_id, category_id) DO UPDATE SET
                member = EXCLUDED.member, changed_at = EXCLUDED.changed_at, changed_by = EXCLUDED.changed_by,
                seq = EXCLUDED.seq
            WHERE EXCLUDED.changed_at > member_novel_category.changed_at
            RETURNING seq
            """, nativeQuery = true)
    List<Long> moveRows(@Param("absorbed") long absorbedId, @Param("kept") long keptId,
            @Param("lastSeq") long lastSeq);

    /** The memberships of these novels whose last change is at or before a seq. */
    default List<MembershipProjection> findOfNovels(Collection<Long> novelRowIds, long upTo) {
        if (novelRowIds.isEmpty()) {
            return List.of();
        }

        return findRowsOfNovels(novelRowIds.toArray(Long[]::new), upTo).stream()
                .map(MembershipRepository::membershipOf).toList();
    }

    /** The memberships changed after one seq and up to another, in the order of their changes. */
    default List<MembershipProjection> findChanged(long userId, long after, long upTo, int limit) {
        return findChangedRows(userId, after, upTo, limit).stream().map(MembershipRepository::membershipOf).toList();
    }

    default void upsert(long userId, List<MembershipProjection> memberships) {
        if (memberships.isEmpty()) {
            return;
        }

        upsertRows(userId, memberships.stream().map(MembershipProjection::novelRowId).toArray(Long[]::new),
                memberships.stream().map(MembershipProjection::categoryId).toArray(Long[]::new),
                memberships.stream().map(MembershipProjection::member).toArray(Boolean[]::new),
                memberships.stream().map(MembershipProjection::at).toArray(Long[]::new),
                memberships.stream().map(row -> textOf(row.changedBy())).toArray(String[]::new),
                memberships.stream().map(MembershipProjection::seq).toArray(Long[]::new));
    }

    /** Moves the memberships of one category onto another, and takes the seqs it gave them from the scope. */
    default void move(Scope scope, long absorbedId, long keptId) {
        long lastSeq = scope.lastSeq();
        long last = moveRows(absorbedId, keptId, lastSeq).stream().mapToLong(Long::longValue).max().orElse(lastSeq);

        scope.skipSeqs(last - lastSeq);
    }

    private static MembershipProjection membershipOf(MembershipRow row) {
        return new MembershipProjection(row.getNovelRowId(), row.getCategoryId(), row.getCategoryUuid(),
                row.getMember(), row.getChangedAt(), row.getChangedBy(), row.getSeq());
    }

    private static @Nullable String textOf(@Nullable UUID uuid) {
        return uuid == null ? null : uuid.toString();
    }

    /** A membership as its row holds it. */
    interface MembershipRow {
        Long getNovelRowId();

        Long getCategoryId();

        UUID getCategoryUuid();

        Boolean getMember();

        Long getChangedAt();

        @Nullable UUID getChangedBy();

        Long getSeq();
    }
}

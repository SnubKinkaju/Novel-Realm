package com.novelrealm.module.sync.category;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.IntFunction;

import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.novelrealm.module.sync.exchange.SyncRequest.SyncNumber;
import com.novelrealm.module.sync.exchange.SyncRequest.SyncText;
import com.novelrealm.module.sync.exchange.SyncResponse.SyncGroup;
import com.novelrealm.module.sync.merge.MemberSyncStateEntity;
import com.novelrealm.module.sync.merge.SyncMergeService.Authors;

/**
 * The categories of the members, read and written a batch at a time: the arrays of a statement give one category per
 * index.
 */
public interface MemberCategoryRepository extends Repository<MemberSyncStateEntity, Long> {

    /** The columns of a category {@link CategoryRow} reads. */
    String SELECT_CATEGORY = """
            SELECT id AS id, uuid AS uuid, name AS name, name_changed_at AS nameAt, name_changed_by AS nameBy,
                   position AS position, position_changed_at AS positionAt, position_changed_by AS positionBy,
                   flags AS flags, flags_changed_at AS flagsAt, flags_changed_by AS flagsBy, deleted_at AS deletedAt,
                   merged_into AS mergedInto, seq AS seq
            FROM member_category
            """;

    @Query(value = SELECT_CATEGORY + "WHERE user_id = :user AND uuid = ANY (CAST(:uuids AS uuid[]))",
            nativeQuery = true)
    List<CategoryRow> findRowsByUuids(@Param("user") long userId, @Param("uuids") String[] uuids);

    @Query(value = "SELECT count(*) FROM member_category WHERE user_id = :user", nativeQuery = true)
    long countOfMember(@Param("user") long userId);

    @Query(value = SELECT_CATEGORY + "WHERE user_id = :user AND deleted_at IS NULL AND name_changed_at > 0 ORDER BY id",
            nativeQuery = true)
    List<CategoryRow> findLiveNamedRows(@Param("user") long userId);

    @Query(value = SELECT_CATEGORY
            + "WHERE user_id = :user AND seq > :after AND seq <= :upTo ORDER BY seq LIMIT :limit", nativeQuery = true)
    List<CategoryRow> findChangedRows(@Param("user") long userId, @Param("after") long after,
            @Param("upTo") long upTo, @Param("limit") int limit);

    /** Writes the categories whole, and answers the id of each. */
    @Query(value = """
            INSERT INTO member_category (user_id, uuid, name, name_changed_at, name_changed_by, position,
                                         position_changed_at, position_changed_by, flags, flags_changed_at,
                                         flags_changed_by, deleted_at, merged_into, seq)
            SELECT :user, row.uuid, row.name, row.name_at, row.name_by, row.position, row.position_at,
                   row.position_by, row.flags, row.flags_at, row.flags_by, row.deleted_at, row.merged_into, row.seq
            FROM unnest(CAST(:uuids AS uuid[]), CAST(:names AS text[]), CAST(:nameAts AS bigint[]),
                        CAST(:nameBy AS uuid[]), CAST(:positions AS int[]), CAST(:positionAts AS bigint[]),
                        CAST(:positionBy AS uuid[]), CAST(:flags AS bigint[]), CAST(:flagsAts AS bigint[]),
                        CAST(:flagsBy AS uuid[]), CAST(:deletedAts AS bigint[]), CAST(:mergedInto AS uuid[]),
                        CAST(:seqs AS bigint[]))
                 AS row(uuid, name, name_at, name_by, position, position_at, position_by, flags, flags_at, flags_by,
                        deleted_at, merged_into, seq)
            ON CONFLICT (user_id, uuid) DO UPDATE SET
                name = EXCLUDED.name, name_changed_at = EXCLUDED.name_changed_at,
                name_changed_by = EXCLUDED.name_changed_by, position = EXCLUDED.position,
                position_changed_at = EXCLUDED.position_changed_at, position_changed_by = EXCLUDED.position_changed_by,
                flags = EXCLUDED.flags, flags_changed_at = EXCLUDED.flags_changed_at,
                flags_changed_by = EXCLUDED.flags_changed_by, deleted_at = EXCLUDED.deleted_at,
                merged_into = EXCLUDED.merged_into, seq = EXCLUDED.seq
            RETURNING uuid AS uuid, id AS id
            """, nativeQuery = true)
    List<StoredRow> upsertRows(@Param("user") long userId, @Param("uuids") String[] uuids,
            @Param("names") String[] names, @Param("nameAts") Long[] nameAts, @Param("nameBy") String[] nameBy,
            @Param("positions") Integer[] positions, @Param("positionAts") Long[] positionAts,
            @Param("positionBy") String[] positionBy, @Param("flags") Long[] flags, @Param("flagsAts") Long[] flagsAts,
            @Param("flagsBy") String[] flagsBy, @Param("deletedAts") Long[] deletedAts,
            @Param("mergedInto") String[] mergedInto, @Param("seqs") Long[] seqs);

    default List<MemberCategoryProjection> findByUuids(long userId, Collection<UUID> uuids) {
        if (uuids.isEmpty()) {
            return List.of();
        }

        return findRowsByUuids(userId, uuids.stream().map(UUID::toString).toArray(String[]::new)).stream()
                .map(MemberCategoryRepository::categoryOf).toList();
    }

    /** The live categories that carry a name, the oldest first. */
    default List<MemberCategoryProjection> findLiveNamed(long userId) {
        return findLiveNamedRows(userId).stream().map(MemberCategoryRepository::categoryOf).toList();
    }

    /** The categories changed after one seq and up to another, in the order of their changes. */
    default List<MemberCategoryProjection> findChanged(long userId, long after, long upTo, int limit) {
        return findChangedRows(userId, after, upTo, limit).stream().map(MemberCategoryRepository::categoryOf)
                .toList();
    }

    /** Writes the categories whole, and answers the id of each by its uuid. */
    default Map<UUID, Long> upsert(long userId, List<MemberCategoryProjection> categories) {
        if (categories.isEmpty()) {
            return Map.of();
        }

        Map<UUID, Long> ids = new HashMap<>();
        upsertRows(userId, array(categories, category -> category.uuid().toString(), String[]::new),
                array(categories, category -> category.name() == null ? "" : category.name().value(), String[]::new),
                array(categories, category -> category.name() == null ? 0L : category.name().at(), Long[]::new),
                authors(categories, SyncGroup.CATEGORY_NAME),
                array(categories, category -> category.order() == null ? 0 : (int) category.order().value(),
                        Integer[]::new),
                array(categories, category -> stampOf(category.order()), Long[]::new),
                authors(categories, SyncGroup.CATEGORY_ORDER),
                array(categories, category -> category.flags() == null ? 0L : category.flags().value(), Long[]::new),
                array(categories, category -> stampOf(category.flags()), Long[]::new),
                authors(categories, SyncGroup.CATEGORY_FLAGS),
                array(categories, MemberCategoryProjection::deletedAt, Long[]::new),
                array(categories, category -> textOf(category.mergedInto()), String[]::new),
                array(categories, MemberCategoryProjection::seq, Long[]::new))
                .forEach(row -> ids.put(row.getUuid(), row.getId()));

        return ids;
    }

    private static MemberCategoryProjection categoryOf(CategoryRow row) {
        long nameAt = row.getNameAt();
        long positionAt = row.getPositionAt();
        long flagsAt = row.getFlagsAt();
        Authors authors = Authors.NONE.and(SyncGroup.CATEGORY_NAME, row.getNameBy())
                .and(SyncGroup.CATEGORY_ORDER, row.getPositionBy()).and(SyncGroup.CATEGORY_FLAGS, row.getFlagsBy());

        return new MemberCategoryProjection(row.getId(), row.getUuid(),
                nameAt == 0 ? null : new SyncText(row.getName(), nameAt),
                positionAt == 0 ? null : new SyncNumber(row.getPosition(), positionAt),
                flagsAt == 0 ? null : new SyncNumber(row.getFlags(), flagsAt), row.getDeletedAt(), row.getMergedInto(),
                authors, row.getSeq());
    }

    private static String[] authors(List<MemberCategoryProjection> categories, SyncGroup group) {
        return array(categories, category -> textOf(category.authors().of(group)), String[]::new);
    }

    private static Long stampOf(@Nullable SyncNumber number) {
        return number == null ? 0L : number.at();
    }

    private static <T> T[] array(List<MemberCategoryProjection> categories,
            Function<MemberCategoryProjection, ? extends @Nullable T> value, IntFunction<T[]> type) {
        return categories.stream().map(value).toArray(type);
    }

    private static @Nullable String textOf(@Nullable UUID uuid) {
        return uuid == null ? null : uuid.toString();
    }

    /** A category as its row holds it, a field never set stamped 0. */
    interface CategoryRow {
        Long getId();

        UUID getUuid();

        String getName();

        Long getNameAt();

        @Nullable UUID getNameBy();

        Integer getPosition();

        Long getPositionAt();

        @Nullable UUID getPositionBy();

        Long getFlags();

        Long getFlagsAt();

        @Nullable UUID getFlagsBy();

        @Nullable Long getDeletedAt();

        @Nullable UUID getMergedInto();

        Long getSeq();
    }

    /** The row a category was written to. */
    interface StoredRow {
        UUID getUuid();

        Long getId();
    }
}

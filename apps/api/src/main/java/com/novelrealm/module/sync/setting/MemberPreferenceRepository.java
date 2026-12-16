package com.novelrealm.module.sync.setting;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.novelrealm.module.sync.merge.MemberSyncStateEntity;

import tools.jackson.databind.json.JsonMapper;

/** The settings of the members that follow them between devices: the arrays of a statement give one per index. */
public interface MemberPreferenceRepository extends Repository<MemberSyncStateEntity, Long> {

    /** The columns of a setting {@link PreferenceRow} reads. */
    String SELECT_PREFERENCE = """
            SELECT key AS key, CAST(value AS text) AS value, changed_at AS changedAt, changed_by AS changedBy,
                   seq AS seq
            FROM member_preference
            """;

    @Query(value = SELECT_PREFERENCE
            + "WHERE user_id = :user AND key = ANY (CAST(:keys AS text[])) AND seq <= :upTo", nativeQuery = true)
    List<PreferenceRow> findRowsByKeys(@Param("user") long userId, @Param("keys") String[] keys,
            @Param("upTo") long upTo);

    @Query(value = SELECT_PREFERENCE
            + "WHERE user_id = :user AND seq > :after AND seq <= :upTo ORDER BY seq LIMIT :limit", nativeQuery = true)
    List<PreferenceRow> findChangedRows(@Param("user") long userId, @Param("after") long after,
            @Param("upTo") long upTo, @Param("limit") int limit);

    @Modifying
    @Query(value = """
            INSERT INTO member_preference (user_id, key, value, changed_at, changed_by, seq)
            SELECT :user, row.key, CAST(row.value AS jsonb), row.changed_at, row.changed_by, row.seq
            FROM unnest(CAST(:keys AS text[]), CAST(:values AS text[]), CAST(:changedAts AS bigint[]),
                        CAST(:changedBy AS uuid[]), CAST(:seqs AS bigint[]))
                 AS row(key, value, changed_at, changed_by, seq)
            ON CONFLICT (user_id, key) DO UPDATE SET
                value = EXCLUDED.value, changed_at = EXCLUDED.changed_at, changed_by = EXCLUDED.changed_by,
                seq = EXCLUDED.seq
            """, nativeQuery = true)
    void upsertRows(@Param("user") long userId, @Param("keys") String[] keys, @Param("values") String[] values,
            @Param("changedAts") Long[] changedAts, @Param("changedBy") String[] changedBy,
            @Param("seqs") Long[] seqs);

    /** The settings of these keys whose last change is at or before a seq. */
    default List<MemberPreferenceProjection> findByKeys(long userId, Collection<String> keys, long upTo) {
        if (keys.isEmpty()) {
            return List.of();
        }

        return findRowsByKeys(userId, keys.toArray(String[]::new), upTo).stream()
                .map(MemberPreferenceRepository::preferenceOf).toList();
    }

    /** The settings changed after one seq and up to another, in the order of their changes. */
    default List<MemberPreferenceProjection> findChanged(long userId, long after, long upTo, int limit) {
        return findChangedRows(userId, after, upTo, limit).stream().map(MemberPreferenceRepository::preferenceOf)
                .toList();
    }

    default void upsert(long userId, List<MemberPreferenceProjection> preferences) {
        if (preferences.isEmpty()) {
            return;
        }

        upsertRows(userId, preferences.stream().map(MemberPreferenceProjection::key).toArray(String[]::new),
                preferences.stream().map(MemberPreferenceProjection::value).toArray(String[]::new),
                preferences.stream().map(MemberPreferenceProjection::at).toArray(Long[]::new),
                preferences.stream().map(row -> textOf(row.changedBy())).toArray(String[]::new),
                preferences.stream().map(MemberPreferenceProjection::seq).toArray(Long[]::new));
    }

    /** A setting, its value written as compact JSON whatever spacing PostgreSQL gives it. */
    private static MemberPreferenceProjection preferenceOf(PreferenceRow row) {
        String value = JsonMapper.shared().readTree(row.getValue()).toString();

        return new MemberPreferenceProjection(row.getKey(), value, row.getChangedAt(), row.getChangedBy(),
                row.getSeq());
    }

    private static @Nullable String textOf(@Nullable UUID uuid) {
        return uuid == null ? null : uuid.toString();
    }

    /** A setting as its row holds it, its value as JSON text. */
    interface PreferenceRow {
        String getKey();

        String getValue();

        Long getChangedAt();

        @Nullable UUID getChangedBy();

        Long getSeq();
    }
}

package com.novelrealm.module.sync.setting;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.novelrealm.module.sync.exchange.SyncNovelId;
import com.novelrealm.module.sync.merge.MemberSyncStateEntity;

/** The clears of the members' histories: the arrays of a statement give one clear per index. */
public interface HistoryClearRepository extends Repository<MemberSyncStateEntity, Long> {

    /** Every clear of the member's history whose last change is at or before a seq. */
    @Query(value = """
            SELECT source AS source, address AS address, at AS at, seq AS seq FROM member_history_clear
            WHERE user_id = :user AND seq <= :upTo
            """, nativeQuery = true)
    List<ClearRow> findRowsOfMember(@Param("user") long userId, @Param("upTo") long upTo);

    @Query(value = """
            SELECT c.source AS source, c.address AS address, c.at AS at, c.seq AS seq
            FROM unnest(CAST(:sources AS text[]), CAST(:addresses AS text[])) AS wanted(source, address)
            JOIN member_history_clear c ON c.user_id = :user AND c.source = wanted.source
                                       AND c.address = wanted.address
            """, nativeQuery = true)
    List<ClearRow> findRowsOfScopes(@Param("user") long userId, @Param("sources") String[] sources,
            @Param("addresses") String[] addresses);

    @Query(value = "SELECT count(*) FROM member_history_clear WHERE user_id = :user", nativeQuery = true)
    long countOfMember(@Param("user") long userId);

    /** Deletes the clears of one novel that a clear of the whole history at {@code at} or later covers. */
    @Modifying
    @Query(value = "DELETE FROM member_history_clear WHERE user_id = :user AND source <> '' AND at <= :at",
            nativeQuery = true)
    void deleteCoveredBy(@Param("user") long userId, @Param("at") long at);

    @Query(value = """
            SELECT source AS source, address AS address, at AS at, seq AS seq FROM member_history_clear
            WHERE user_id = :user AND seq > :after AND seq <= :upTo ORDER BY seq LIMIT :limit
            """, nativeQuery = true)
    List<ClearRow> findChangedRows(@Param("user") long userId, @Param("after") long after, @Param("upTo") long upTo,
            @Param("limit") int limit);

    @Modifying
    @Query(value = """
            INSERT INTO member_history_clear (user_id, source, address, at, seq)
            SELECT :user, row.source, row.address, row.at, row.seq
            FROM unnest(CAST(:sources AS text[]), CAST(:addresses AS text[]), CAST(:ats AS bigint[]),
                        CAST(:seqs AS bigint[])) AS row(source, address, at, seq)
            ON CONFLICT (user_id, source, address) DO UPDATE SET at = EXCLUDED.at, seq = EXCLUDED.seq
            WHERE EXCLUDED.at > member_history_clear.at
            """, nativeQuery = true)
    void upsertRows(@Param("user") long userId, @Param("sources") String[] sources,
            @Param("addresses") String[] addresses, @Param("ats") Long[] ats, @Param("seqs") Long[] seqs);

    /** Every clear of the member's history whose last change is at or before a seq. */
    default List<HistoryClearProjection> findOfMember(long userId, long upTo) {
        return findRowsOfMember(userId, upTo).stream().map(HistoryClearRepository::clearOf).toList();
    }

    /** The clears of these scopes the member holds, a scope given as the source and the address it clears. */
    default List<HistoryClearProjection> findOfScopes(long userId, Collection<SyncNovelId> scopes) {
        if (scopes.isEmpty()) {
            return List.of();
        }

        return findRowsOfScopes(userId, scopes.stream().map(SyncNovelId::source).toArray(String[]::new),
                scopes.stream().map(SyncNovelId::url).toArray(String[]::new)).stream()
                .map(HistoryClearRepository::clearOf).toList();
    }

    /** The clears changed after one seq and up to another, in the order of their changes. */
    default List<HistoryClearProjection> findChanged(long userId, long after, long upTo, int limit) {
        return findChangedRows(userId, after, upTo, limit).stream().map(HistoryClearRepository::clearOf).toList();
    }

    default void upsert(long userId, List<HistoryClearProjection> clears) {
        if (clears.isEmpty()) {
            return;
        }

        upsertRows(userId, clears.stream().map(HistoryClearProjection::source).toArray(String[]::new),
                clears.stream().map(HistoryClearProjection::address).toArray(String[]::new),
                clears.stream().map(HistoryClearProjection::at).toArray(Long[]::new),
                clears.stream().map(HistoryClearProjection::seq).toArray(Long[]::new));
    }

    private static HistoryClearProjection clearOf(ClearRow row) {
        return new HistoryClearProjection(row.getSource(), row.getAddress(), row.getAt(), row.getSeq());
    }

    /** A clear as its row holds it. */
    interface ClearRow {
        String getSource();

        String getAddress();

        Long getAt();

        Long getSeq();
    }
}

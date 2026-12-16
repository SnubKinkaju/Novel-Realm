package com.novelrealm.module.sync.chapter;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.function.ToLongFunction;

import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.novelrealm.module.sync.exchange.SyncRequest.SyncFinished;
import com.novelrealm.module.sync.exchange.SyncRequest.SyncFlag;
import com.novelrealm.module.sync.exchange.SyncRequest.SyncPosition;
import com.novelrealm.module.sync.exchange.SyncRequest.SyncReading;
import com.novelrealm.module.sync.exchange.SyncResponse.SyncGroup;
import com.novelrealm.module.sync.merge.MemberSyncStateEntity;
import com.novelrealm.module.sync.merge.SyncMergeService.Authors;
import com.novelrealm.module.sync.merge.SyncMergeService.Scope;
import com.novelrealm.module.sync.setting.HistoryClearProjection;

/**
 * The chapters of the members' novels, read and written a batch at a time: the arrays of a statement give one chapter
 * per index.
 */
public interface MemberChapterRepository extends Repository<MemberSyncStateEntity, Long> {

    /** The columns of a chapter {@link ChapterRow} reads, from a chapter {@code c} and the catalogue's {@code k}. */
    String SELECT_CHAPTER = """
            SELECT c.id AS id, c.member_novel_id AS novelRowId, c.address AS address, c.name AS name,
                   CAST(c.number AS numeric) AS number, c.read AS read, c.read_changed_at AS readAt,
                   c.read_changed_by AS readBy, c.bookmark AS bookmark, c.bookmark_changed_at AS bookmarkAt,
                   c.bookmark_changed_by AS bookmarkBy,
                   CAST(EXTRACT(EPOCH FROM c.finished_at) * 1000 AS bigint) AS finishedMs,
                   c.finished_changed_at AS finishedAt, c.finished_changed_by AS finishedBy, c.block AS block,
                   c.block_offset AS blockOffset, c.position_changed_at AS positionAt,
                   c.position_changed_by AS positionBy,
                   CAST(EXTRACT(EPOCH FROM c.last_read_at) * 1000 AS bigint) AS lastReadMs,
                   c.last_read_changed_at AS lastReadAt, c.last_read_changed_by AS lastReadBy,
                   c.read_duration_ms AS duration, c.chapter_id AS chapterId, k.chapter_number AS ordinal, c.seq AS seq
            """;

    @Query(value = SELECT_CHAPTER + """
            FROM unnest(CAST(:novels AS bigint[]), CAST(:addresses AS text[])) AS wanted(novel, address)
            JOIN member_chapter c ON c.member_novel_id = wanted.novel AND c.address = wanted.address
            LEFT JOIN chapters k ON k.id = c.chapter_id
            """, nativeQuery = true)
    List<ChapterRow> findRowsByKeys(@Param("novels") Long[] novelRowIds, @Param("addresses") String[] addresses);

    @Query(value = SELECT_CHAPTER + """
            FROM member_chapter c LEFT JOIN chapters k ON k.id = c.chapter_id
            WHERE c.user_id = :user AND c.seq > :after AND c.seq <= :upTo ORDER BY c.seq LIMIT :limit
            """, nativeQuery = true)
    List<ChapterRow> findChangedRows(@Param("user") long userId, @Param("after") long after,
            @Param("upTo") long upTo, @Param("limit") int limit);

    @Query(value = "SELECT count(*) FROM member_chapter WHERE user_id = :user", nativeQuery = true)
    long countOfMember(@Param("user") long userId);

    @Modifying
    @Query(value = """
            INSERT INTO member_chapter (member_novel_id, user_id, address, name, number, read, read_changed_at,
                                        read_changed_by, bookmark, bookmark_changed_at, bookmark_changed_by,
                                        finished_at, finished_changed_at, finished_changed_by, block, block_offset,
                                        position_changed_at, position_changed_by, last_read_at, last_read_changed_at,
                                        last_read_changed_by, read_duration_ms, chapter_id, seq)
            SELECT row.novel, :user, row.address, row.name, row.number, row.read, row.read_at, row.read_by,
                   row.bookmark, row.bookmark_at, row.bookmark_by,
                   TIMESTAMPTZ 'epoch' + row.finished_ms * INTERVAL '1 millisecond', row.finished_at, row.finished_by,
                   row.block, row.block_offset, row.position_at, row.position_by,
                   TIMESTAMPTZ 'epoch' + row.last_read_ms * INTERVAL '1 millisecond', row.last_read_at,
                   row.last_read_by, row.duration, row.chapter_id, row.seq
            FROM unnest(CAST(:novels AS bigint[]), CAST(:addresses AS text[]), CAST(:names AS text[]),
                        CAST(:numbers AS real[]), CAST(:reads AS boolean[]), CAST(:readAts AS bigint[]),
                        CAST(:readBy AS uuid[]), CAST(:bookmarks AS boolean[]), CAST(:bookmarkAts AS bigint[]),
                        CAST(:bookmarkBy AS uuid[]), CAST(:finishedMs AS bigint[]), CAST(:finishedAts AS bigint[]),
                        CAST(:finishedBy AS uuid[]), CAST(:blocks AS int[]), CAST(:offsets AS int[]),
                        CAST(:positionAts AS bigint[]), CAST(:positionBy AS uuid[]), CAST(:lastReadMs AS bigint[]),
                        CAST(:lastReadAts AS bigint[]), CAST(:lastReadBy AS uuid[]), CAST(:durations AS bigint[]),
                        CAST(:chapters AS bigint[]), CAST(:seqs AS bigint[]))
                 AS row(novel, address, name, number, read, read_at, read_by, bookmark, bookmark_at, bookmark_by,
                        finished_ms, finished_at, finished_by, block, block_offset, position_at, position_by,
                        last_read_ms, last_read_at, last_read_by, duration, chapter_id, seq)
            ON CONFLICT (member_novel_id, address) DO UPDATE SET
                name = EXCLUDED.name, number = EXCLUDED.number, read = EXCLUDED.read,
                read_changed_at = EXCLUDED.read_changed_at, read_changed_by = EXCLUDED.read_changed_by,
                bookmark = EXCLUDED.bookmark, bookmark_changed_at = EXCLUDED.bookmark_changed_at,
                bookmark_changed_by = EXCLUDED.bookmark_changed_by, finished_at = EXCLUDED.finished_at,
                finished_changed_at = EXCLUDED.finished_changed_at, finished_changed_by = EXCLUDED.finished_changed_by,
                block = EXCLUDED.block, block_offset = EXCLUDED.block_offset,
                position_changed_at = EXCLUDED.position_changed_at, position_changed_by = EXCLUDED.position_changed_by,
                last_read_at = EXCLUDED.last_read_at, last_read_changed_at = EXCLUDED.last_read_changed_at,
                last_read_changed_by = EXCLUDED.last_read_changed_by, read_duration_ms = EXCLUDED.read_duration_ms,
                chapter_id = coalesce(EXCLUDED.chapter_id, member_chapter.chapter_id), seq = EXCLUDED.seq
            """, nativeQuery = true)
    void upsertRows(@Param("user") long userId, @Param("novels") Long[] novels,
            @Param("addresses") String[] addresses, @Param("names") String[] names, @Param("numbers") Double[] numbers,
            @Param("reads") Boolean[] reads, @Param("readAts") Long[] readAts, @Param("readBy") String[] readBy,
            @Param("bookmarks") Boolean[] bookmarks, @Param("bookmarkAts") Long[] bookmarkAts,
            @Param("bookmarkBy") String[] bookmarkBy, @Param("finishedMs") Long[] finishedMs,
            @Param("finishedAts") Long[] finishedAts, @Param("finishedBy") String[] finishedBy,
            @Param("blocks") Integer[] blocks, @Param("offsets") Integer[] offsets,
            @Param("positionAts") Long[] positionAts, @Param("positionBy") String[] positionBy,
            @Param("lastReadMs") Long[] lastReadMs, @Param("lastReadAts") Long[] lastReadAts,
            @Param("lastReadBy") String[] lastReadBy, @Param("durations") Long[] durations,
            @Param("chapters") Long[] chapters, @Param("seqs") Long[] seqs);

    /**
     * Clears in one statement the readings the clears of the history cover and that were stamped before them, each
     * reading taking the stamp of the latest clear that covers it and the next seq, and answers those seqs; a reading
     * stamped after the clears stays. A clear with an empty source covers the whole history.
     */
    @Query(value = """
            UPDATE member_chapter c SET last_read_at = NULL, last_read_changed_at = cleared.at,
                                        seq = :lastSeq + cleared.rank
            FROM (SELECT r.id, max(clear.at) AS at, row_number() OVER (ORDER BY r.id) AS rank
                  FROM member_chapter r JOIN member_novel n ON n.id = r.member_novel_id
                  JOIN unnest(CAST(:sources AS text[]), CAST(:addresses AS text[]), CAST(:ats AS bigint[]))
                       AS clear(source, address, at)
                    ON clear.source = '' OR (n.source = clear.source AND n.address = clear.address)
                  WHERE r.user_id = :user AND r.last_read_at IS NOT NULL AND r.last_read_changed_at < clear.at
                  GROUP BY r.id) cleared
            WHERE c.id = cleared.id
            RETURNING c.seq
            """, nativeQuery = true)
    List<Long> clearReadingsOf(@Param("user") long userId, @Param("lastSeq") long lastSeq,
            @Param("sources") String[] sources, @Param("addresses") String[] addresses, @Param("ats") Long[] ats);

    /** The chapters at these addresses of these novels. */
    default List<MemberChapterProjection> findByKeys(Collection<ChapterKey> keys) {
        if (keys.isEmpty()) {
            return List.of();
        }

        return findRowsByKeys(keys.stream().map(ChapterKey::novelRowId).toArray(Long[]::new),
                keys.stream().map(ChapterKey::url).toArray(String[]::new)).stream()
                .map(MemberChapterRepository::chapterOf).toList();
    }

    /** The chapters changed after one seq and up to another, in the order of their changes. */
    default List<MemberChapterProjection> findChanged(long userId, long after, long upTo, int limit) {
        return findChangedRows(userId, after, upTo, limit).stream().map(MemberChapterRepository::chapterOf).toList();
    }

    default void upsert(long userId, List<MemberChapterProjection> chapters) {
        if (chapters.isEmpty()) {
            return;
        }

        upsertRows(userId, array(chapters, MemberChapterProjection::novelRowId, Long[]::new),
                array(chapters, MemberChapterProjection::url, String[]::new),
                array(chapters, MemberChapterProjection::name, String[]::new),
                array(chapters, MemberChapterProjection::number, Double[]::new),
                array(chapters, chapter -> chapter.read() != null && chapter.read().value(), Boolean[]::new),
                array(chapters, chapter -> stampOf(chapter.read(), SyncFlag::at), Long[]::new),
                authors(chapters, SyncGroup.READ),
                array(chapters, chapter -> chapter.bookmark() != null && chapter.bookmark().value(), Boolean[]::new),
                array(chapters, chapter -> stampOf(chapter.bookmark(), SyncFlag::at), Long[]::new),
                authors(chapters, SyncGroup.BOOKMARK),
                array(chapters, chapter -> chapter.finished() == null ? null : chapter.finished().value(),
                        Long[]::new),
                array(chapters, chapter -> stampOf(chapter.finished(), SyncFinished::at), Long[]::new),
                authors(chapters, SyncGroup.FINISHED),
                array(chapters, chapter -> chapter.position() == null ? 0 : chapter.position().block(),
                        Integer[]::new),
                array(chapters, chapter -> chapter.position() == null ? 0 : chapter.position().offset(),
                        Integer[]::new),
                array(chapters, chapter -> stampOf(chapter.position(), SyncPosition::at), Long[]::new),
                authors(chapters, SyncGroup.POSITION),
                array(chapters, chapter -> chapter.history() == null ? null : chapter.history().readAt(),
                        Long[]::new),
                array(chapters, chapter -> stampOf(chapter.history(), SyncReading::at), Long[]::new),
                authors(chapters, SyncGroup.HISTORY),
                array(chapters, MemberChapterProjection::durationTotal, Long[]::new),
                array(chapters, MemberChapterProjection::chapterId, Long[]::new),
                array(chapters, MemberChapterProjection::seq, Long[]::new));
    }

    /** Clears the readings the clears cover, and takes the seqs it gave them from the scope. */
    default void clearReadings(Scope scope, List<HistoryClearProjection> clears) {
        if (clears.isEmpty()) {
            return;
        }

        long lastSeq = scope.lastSeq();
        long last = clearReadingsOf(scope.userId(), lastSeq,
                clears.stream().map(HistoryClearProjection::source).toArray(String[]::new),
                clears.stream().map(HistoryClearProjection::address).toArray(String[]::new),
                clears.stream().map(HistoryClearProjection::at).toArray(Long[]::new))
                .stream().mapToLong(Long::longValue).max().orElse(lastSeq);

        scope.skipSeqs(last - lastSeq);
    }

    private static MemberChapterProjection chapterOf(ChapterRow row) {
        long readAt = row.getReadAt();
        long bookmarkAt = row.getBookmarkAt();
        long finishedAt = row.getFinishedAt();
        long positionAt = row.getPositionAt();
        long lastReadAt = row.getLastReadAt();
        Authors authors = Authors.NONE.and(SyncGroup.READ, row.getReadBy())
                .and(SyncGroup.BOOKMARK, row.getBookmarkBy()).and(SyncGroup.FINISHED, row.getFinishedBy())
                .and(SyncGroup.POSITION, row.getPositionBy()).and(SyncGroup.HISTORY, row.getLastReadBy());

        return new MemberChapterProjection(row.getId(), row.getNovelRowId(), row.getAddress(), row.getName(),
                row.getNumber().doubleValue(), readAt == 0 ? null : new SyncFlag(row.getRead(), readAt),
                bookmarkAt == 0 ? null : new SyncFlag(row.getBookmark(), bookmarkAt),
                finishedAt == 0 ? null : new SyncFinished(row.getFinishedMs(), finishedAt),
                positionAt == 0 ? null : new SyncPosition(row.getBlock(), row.getBlockOffset(), positionAt),
                lastReadAt == 0 ? null : new SyncReading(row.getLastReadMs(), lastReadAt), row.getDuration(),
                row.getChapterId(), row.getOrdinal(), authors, row.getSeq());
    }

    private static String[] authors(List<MemberChapterProjection> chapters, SyncGroup group) {
        return array(chapters, chapter -> textOf(chapter.authors().of(group)), String[]::new);
    }

    private static <G> long stampOf(@Nullable G group, ToLongFunction<G> at) {
        return group == null ? 0L : at.applyAsLong(group);
    }

    private static <T> T[] array(
            List<MemberChapterProjection> chapters, Function<MemberChapterProjection, ? extends @Nullable T> value,
            IntFunction<T[]> type) {
        return chapters.stream().map(value).toArray(type);
    }

    private static @Nullable String textOf(@Nullable UUID uuid) {
        return uuid == null ? null : uuid.toString();
    }

    /** A chapter's address within one of the member's novels. */
    record ChapterKey(long novelRowId, String url) {}

    /** A chapter as its row holds it, a group never set stamped 0. */
    interface ChapterRow {
        Long getId();

        Long getNovelRowId();

        String getAddress();

        String getName();

        BigDecimal getNumber();

        Boolean getRead();

        Long getReadAt();

        @Nullable UUID getReadBy();

        Boolean getBookmark();

        Long getBookmarkAt();

        @Nullable UUID getBookmarkBy();

        @Nullable Long getFinishedMs();

        Long getFinishedAt();

        @Nullable UUID getFinishedBy();

        Integer getBlock();

        Integer getBlockOffset();

        Long getPositionAt();

        @Nullable UUID getPositionBy();

        @Nullable Long getLastReadMs();

        Long getLastReadAt();

        @Nullable UUID getLastReadBy();

        Long getDuration();

        @Nullable Long getChapterId();

        @Nullable Integer getOrdinal();

        Long getSeq();
    }
}

package com.novelrealm.module.sync.novel;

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

import com.novelrealm.module.sync.exchange.SyncNovelId;
import com.novelrealm.module.sync.exchange.SyncRequest.SyncCover;
import com.novelrealm.module.sync.exchange.SyncRequest.SyncFavorite;
import com.novelrealm.module.sync.exchange.SyncRequest.SyncMove;
import com.novelrealm.module.sync.exchange.SyncRequest.SyncNumber;
import com.novelrealm.module.sync.exchange.SyncRequest.SyncSnapshot;
import com.novelrealm.module.sync.exchange.SyncRequest.SyncText;
import com.novelrealm.module.sync.exchange.SyncResponse.SyncGroup;
import com.novelrealm.module.sync.merge.MemberSyncStateEntity;
import com.novelrealm.module.sync.merge.SyncMergeService.Authors;

/**
 * The novels of the members, read and written a batch at a time: the arrays of a statement give one novel per index.
 */
public interface MemberNovelRepository extends Repository<MemberSyncStateEntity, Long> {

    /** The columns of a novel {@link NovelRow} reads, from a novel {@code n} and its edition {@code e}. */
    String SELECT_NOVEL = """
            SELECT n.id AS id, n.source AS source, n.address AS address, n.title AS title, n.author AS author,
                   n.cover_url AS coverUrl, CAST(n.status AS integer) AS status,
                   CAST(EXTRACT(EPOCH FROM n.favorite_at) * 1000 AS bigint) AS favoriteMs,
                   n.favorite_changed_at AS favoriteAt, n.favorite_changed_by AS favoriteBy, n.notes AS notes,
                   n.notes_changed_at AS notesAt, n.notes_changed_by AS notesBy, n.chapter_flags AS flags,
                   n.chapter_flags_changed_at AS flagsAt, n.chapter_flags_changed_by AS flagsBy,
                   n.moved_to_source AS movedSource, n.moved_to_address AS movedAddress, n.moved_changed_at AS movedAt,
                   n.moved_changed_by AS movedBy, CAST(n.custom_cover AS text) AS cover,
                   n.custom_cover_changed_at AS coverAt, n.custom_cover_changed_by AS coverBy,
                   n.edition_id AS editionId, e.novel_id AS workId, n.seq AS seq
            """;

    @Query(value = SELECT_NOVEL + """
            FROM unnest(CAST(:sources AS text[]), CAST(:addresses AS text[])) AS wanted(source, address)
            JOIN member_novel n ON n.user_id = :user AND n.source = wanted.source AND n.address = wanted.address
            LEFT JOIN novel_editions e ON e.id = n.edition_id
            """, nativeQuery = true)
    List<NovelRow> findRowsByKeys(@Param("user") long userId, @Param("sources") String[] sources,
            @Param("addresses") String[] addresses);

    @Query(value = SELECT_NOVEL + """
            FROM member_novel n LEFT JOIN novel_editions e ON e.id = n.edition_id
            WHERE n.id = ANY (CAST(:ids AS bigint[]))
            """, nativeQuery = true)
    List<NovelRow> findRowsByIds(@Param("ids") Long[] ids);

    @Query(value = SELECT_NOVEL + """
            FROM member_novel n LEFT JOIN novel_editions e ON e.id = n.edition_id
            WHERE n.user_id = :user AND n.seq > :after AND n.seq <= :upTo ORDER BY n.seq LIMIT :limit
            """, nativeQuery = true)
    List<NovelRow> findChangedRows(@Param("user") long userId, @Param("after") long after, @Param("upTo") long upTo,
            @Param("limit") int limit);

    @Query(value = "SELECT count(*) FROM member_novel WHERE user_id = :user", nativeQuery = true)
    long countOfMember(@Param("user") long userId);

    /** Writes the novels whole, and answers the row of each. */
    @Query(value = """
            INSERT INTO member_novel (user_id, source, address, title, author, cover_url, status, favorite_at,
                                      favorite_changed_at, favorite_changed_by, notes, notes_changed_at,
                                      notes_changed_by, chapter_flags, chapter_flags_changed_at,
                                      chapter_flags_changed_by, moved_to_source, moved_to_address, moved_changed_at,
                                      moved_changed_by, custom_cover, custom_cover_changed_at,
                                      custom_cover_changed_by, edition_id, seq)
            SELECT :user, row.source, row.address, row.title, row.author, row.cover_url, row.status,
                   TIMESTAMPTZ 'epoch' + row.favorite_ms * INTERVAL '1 millisecond', row.favorite_at, row.favorite_by,
                   row.notes, row.notes_at, row.notes_by, row.flags, row.flags_at, row.flags_by, row.moved_source,
                   row.moved_address, row.moved_at, row.moved_by, row.cover, row.cover_at, row.cover_by,
                   row.edition_id, row.seq
            FROM unnest(CAST(:sources AS text[]), CAST(:addresses AS text[]), CAST(:titles AS text[]),
                        CAST(:authors AS text[]), CAST(:coverUrls AS text[]), CAST(:statuses AS smallint[]),
                        CAST(:favoriteMs AS bigint[]), CAST(:favoriteAts AS bigint[]), CAST(:favoriteBy AS uuid[]),
                        CAST(:notes AS text[]), CAST(:notesAts AS bigint[]), CAST(:notesBy AS uuid[]),
                        CAST(:flags AS bigint[]), CAST(:flagsAts AS bigint[]), CAST(:flagsBy AS uuid[]),
                        CAST(:movedSources AS text[]), CAST(:movedAddresses AS text[]), CAST(:movedAts AS bigint[]),
                        CAST(:movedBy AS uuid[]), CAST(:covers AS text[]), CAST(:coverAts AS bigint[]),
                        CAST(:coverBy AS uuid[]), CAST(:editions AS bigint[]), CAST(:seqs AS bigint[]))
                 AS row(source, address, title, author, cover_url, status, favorite_ms, favorite_at, favorite_by,
                        notes, notes_at, notes_by, flags, flags_at, flags_by, moved_source, moved_address, moved_at,
                        moved_by, cover, cover_at, cover_by, edition_id, seq)
            ON CONFLICT (user_id, source, address) DO UPDATE SET
                title = EXCLUDED.title, author = EXCLUDED.author, cover_url = EXCLUDED.cover_url,
                status = EXCLUDED.status, favorite_at = EXCLUDED.favorite_at,
                favorite_changed_at = EXCLUDED.favorite_changed_at,
                favorite_changed_by = EXCLUDED.favorite_changed_by, notes = EXCLUDED.notes,
                notes_changed_at = EXCLUDED.notes_changed_at, notes_changed_by = EXCLUDED.notes_changed_by,
                chapter_flags = EXCLUDED.chapter_flags, chapter_flags_changed_at = EXCLUDED.chapter_flags_changed_at,
                chapter_flags_changed_by = EXCLUDED.chapter_flags_changed_by,
                moved_to_source = EXCLUDED.moved_to_source, moved_to_address = EXCLUDED.moved_to_address,
                moved_changed_at = EXCLUDED.moved_changed_at, moved_changed_by = EXCLUDED.moved_changed_by,
                custom_cover = EXCLUDED.custom_cover, custom_cover_changed_at = EXCLUDED.custom_cover_changed_at,
                custom_cover_changed_by = EXCLUDED.custom_cover_changed_by,
                edition_id = coalesce(EXCLUDED.edition_id, member_novel.edition_id), seq = EXCLUDED.seq
            RETURNING source AS source, address AS address, id AS id
            """, nativeQuery = true)
    List<StoredRow> upsertRows(@Param("user") long userId, @Param("sources") String[] sources,
            @Param("addresses") String[] addresses, @Param("titles") String[] titles,
            @Param("authors") String[] authors, @Param("coverUrls") String[] coverUrls,
            @Param("statuses") Integer[] statuses, @Param("favoriteMs") Long[] favoriteMs,
            @Param("favoriteAts") Long[] favoriteAts, @Param("favoriteBy") String[] favoriteBy,
            @Param("notes") String[] notes, @Param("notesAts") Long[] notesAts,
            @Param("notesBy") String[] notesBy, @Param("flags") Long[] flags,
            @Param("flagsAts") Long[] flagsAts, @Param("flagsBy") String[] flagsBy,
            @Param("movedSources") String[] movedSources,
            @Param("movedAddresses") String[] movedAddresses, @Param("movedAts") Long[] movedAts,
            @Param("movedBy") String[] movedBy, @Param("covers") String[] covers,
            @Param("coverAts") Long[] coverAts, @Param("coverBy") String[] coverBy,
            @Param("editions") Long[] editions, @Param("seqs") Long[] seqs);

    /** The member's novels at these addresses. */
    default List<MemberNovelProjection> findByKeys(long userId, Collection<SyncNovelId> keys) {
        if (keys.isEmpty()) {
            return List.of();
        }

        return findRowsByKeys(userId, keys.stream().map(SyncNovelId::source).toArray(String[]::new),
                keys.stream().map(SyncNovelId::url).toArray(String[]::new)).stream()
                .map(MemberNovelRepository::novelOf).toList();
    }

    default List<MemberNovelProjection> findByIds(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }

        return findRowsByIds(ids.toArray(Long[]::new)).stream().map(MemberNovelRepository::novelOf).toList();
    }

    /** The novels changed after one seq and up to another, in the order of their changes. */
    default List<MemberNovelProjection> findChanged(long userId, long after, long upTo, int limit) {
        return findChangedRows(userId, after, upTo, limit).stream().map(MemberNovelRepository::novelOf).toList();
    }

    /** Writes the novels whole, and answers the row of each by its address. */
    default Map<SyncNovelId, Long> upsert(long userId, List<MemberNovelProjection> novels) {
        if (novels.isEmpty()) {
            return Map.of();
        }

        Map<SyncNovelId, Long> ids = new HashMap<>();
        upsertRows(userId, array(novels, novel -> novel.key().source(), String[]::new),
                array(novels, novel -> novel.key().url(), String[]::new),
                array(novels, novel -> novel.snapshot().title(), String[]::new),
                array(novels, novel -> novel.snapshot().author(), String[]::new),
                array(novels, novel -> novel.snapshot().cover(), String[]::new),
                array(novels, novel -> novel.snapshot().status(), Integer[]::new),
                array(novels, novel -> novel.favorite() == null ? null : novel.favorite().addedAt(), Long[]::new),
                array(novels, novel -> novel.favorite() == null ? 0L : novel.favorite().at(), Long[]::new),
                authors(novels, SyncGroup.FAVORITE),
                array(novels, novel -> novel.notes() == null ? "" : novel.notes().value(), String[]::new),
                array(novels, novel -> novel.notes() == null ? 0L : novel.notes().at(), Long[]::new),
                authors(novels, SyncGroup.NOTES),
                array(novels, novel -> novel.chapterFlags() == null ? 0L : novel.chapterFlags().value(), Long[]::new),
                array(novels, novel -> novel.chapterFlags() == null ? 0L : novel.chapterFlags().at(), Long[]::new),
                authors(novels, SyncGroup.CHAPTER_FLAGS),
                array(novels, novel -> novel.movedTo() == null ? null : novel.movedTo().source(), String[]::new),
                array(novels, novel -> novel.movedTo() == null ? null : novel.movedTo().url(), String[]::new),
                array(novels, novel -> novel.movedTo() == null ? 0L : novel.movedTo().at(), Long[]::new),
                authors(novels, SyncGroup.MOVED_TO),
                array(novels, novel -> novel.customCover() == null ? null : novel.customCover().sha256(),
                        String[]::new),
                array(novels, novel -> novel.customCover() == null ? 0L : novel.customCover().at(), Long[]::new),
                authors(novels, SyncGroup.CUSTOM_COVER),
                array(novels, MemberNovelProjection::editionId, Long[]::new),
                array(novels, MemberNovelProjection::seq, Long[]::new))
                .forEach(row -> ids.put(new SyncNovelId(row.getSource(), row.getAddress()), row.getId()));

        return ids;
    }

    private static String[] authors(List<MemberNovelProjection> novels, SyncGroup group) {
        return array(novels, novel -> textOf(novel.authors().of(group)), String[]::new);
    }

    private static MemberNovelProjection novelOf(NovelRow row) {
        long favoriteAt = row.getFavoriteAt();
        long notesAt = row.getNotesAt();
        long flagsAt = row.getFlagsAt();
        long movedAt = row.getMovedAt();
        long coverAt = row.getCoverAt();
        Authors authors = Authors.NONE.and(SyncGroup.FAVORITE, row.getFavoriteBy())
                .and(SyncGroup.NOTES, row.getNotesBy()).and(SyncGroup.CHAPTER_FLAGS, row.getFlagsBy())
                .and(SyncGroup.MOVED_TO, row.getMovedBy()).and(SyncGroup.CUSTOM_COVER, row.getCoverBy());

        return new MemberNovelProjection(row.getId(), new SyncNovelId(row.getSource(), row.getAddress()),
                new SyncSnapshot(row.getTitle(), row.getAuthor(), row.getCoverUrl(), row.getStatus()),
                favoriteAt == 0 ? null : new SyncFavorite(row.getFavoriteMs(), favoriteAt),
                notesAt == 0 ? null : new SyncText(row.getNotes(), notesAt),
                flagsAt == 0 ? null : new SyncNumber(row.getFlags(), flagsAt),
                movedAt == 0 ? null : new SyncMove(row.getMovedSource(), row.getMovedAddress(), movedAt),
                coverAt == 0 ? null : new SyncCover(row.getCover(), coverAt), row.getEditionId(), row.getWorkId(),
                authors, row.getSeq());
    }

    private static <T> T[] array(
            List<MemberNovelProjection> novels, Function<MemberNovelProjection, ? extends @Nullable T> value,
            IntFunction<T[]> type) {
        return novels.stream().map(value).toArray(type);
    }

    private static @Nullable String textOf(@Nullable UUID uuid) {
        return uuid == null ? null : uuid.toString();
    }

    /** A novel as its row holds it, a group never set stamped 0. */
    interface NovelRow {
        Long getId();

        String getSource();

        String getAddress();

        String getTitle();

        @Nullable String getAuthor();

        @Nullable String getCoverUrl();

        @Nullable Integer getStatus();

        @Nullable Long getFavoriteMs();

        Long getFavoriteAt();

        @Nullable UUID getFavoriteBy();

        String getNotes();

        Long getNotesAt();

        @Nullable UUID getNotesBy();

        Long getFlags();

        Long getFlagsAt();

        @Nullable UUID getFlagsBy();

        @Nullable String getMovedSource();

        @Nullable String getMovedAddress();

        Long getMovedAt();

        @Nullable UUID getMovedBy();

        @Nullable String getCover();

        Long getCoverAt();

        @Nullable UUID getCoverBy();

        @Nullable Long getEditionId();

        @Nullable Long getWorkId();

        Long getSeq();
    }

    /** The row a novel was written to. */
    interface StoredRow {
        String getSource();

        String getAddress();

        Long getId();
    }
}

package com.novelrealm.module.sync.link;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.novelrealm.module.sync.exchange.SyncNovelId;
import com.novelrealm.module.sync.merge.MemberSyncStateEntity;

/**
 * The editions and chapters of the catalogue at the addresses of a batch, read in one query each: the arrays of a
 * query give one address per index.
 */
public interface CatalogLinkRepository extends Repository<MemberSyncStateEntity, Long> {

    @Query(value = """
            SELECT e.source AS source, e.address AS address, e.id AS editionId, e.novel_id AS workId
            FROM unnest(CAST(:sources AS text[]), CAST(:addresses AS text[])) AS wanted(source, address)
            JOIN novel_editions e ON e.source = wanted.source AND e.address = wanted.address
            """, nativeQuery = true)
    List<EditionRow> findEditionsAt(@Param("sources") String[] sources, @Param("addresses") String[] addresses);

    @Query(value = """
            SELECT c.edition_id AS editionId, c.address AS address, c.id AS chapterId, c.chapter_number AS ordinal
            FROM unnest(CAST(:editions AS bigint[]), CAST(:addresses AS text[])) AS wanted(edition_id, address)
            JOIN chapters c ON c.edition_id = wanted.edition_id AND c.address = wanted.address
            """, nativeQuery = true)
    List<ChapterRow> findChaptersAt(@Param("editions") Long[] editionIds, @Param("addresses") String[] addresses);

    /** The editions at these addresses, by address: an address the catalogue lacks has no entry. */
    default Map<SyncNovelId, EditionLink> editionsAt(Collection<SyncNovelId> novels) {
        if (novels.isEmpty()) {
            return Map.of();
        }

        Map<SyncNovelId, EditionLink> editions = new HashMap<>();
        findEditionsAt(novels.stream().map(SyncNovelId::source).toArray(String[]::new),
                novels.stream().map(SyncNovelId::url).toArray(String[]::new))
                .forEach(row -> editions.put(new SyncNovelId(row.getSource(), row.getAddress()),
                        new EditionLink(row.getEditionId(), row.getWorkId())));

        return editions;
    }

    /** The chapters at these addresses of these editions, by edition and address. */
    default Map<ChapterAddress, ChapterLink> chaptersAt(Collection<ChapterAddress> chapters) {
        if (chapters.isEmpty()) {
            return Map.of();
        }

        Map<ChapterAddress, ChapterLink> links = new HashMap<>();
        findChaptersAt(chapters.stream().map(ChapterAddress::editionId).toArray(Long[]::new),
                chapters.stream().map(ChapterAddress::address).toArray(String[]::new))
                .forEach(row -> links.put(new ChapterAddress(row.getEditionId(), row.getAddress()),
                        new ChapterLink(row.getChapterId(), row.getOrdinal())));

        return links;
    }

    /**
     * The edition of the catalogue at a novel's address.
     *
     * @param workId the work that holds it today
     */
    record EditionLink(long editionId, long workId) {}

    /** A chapter's address within an edition of the catalogue. */
    record ChapterAddress(long editionId, String address) {}

    /**
     * The chapter of the catalogue at an address.
     *
     * @param ordinal its place in its edition
     */
    record ChapterLink(long chapterId, int ordinal) {}

    /** An edition of the catalogue and its work. */
    interface EditionRow {
        String getSource();

        String getAddress();

        Long getEditionId();

        Long getWorkId();
    }

    /** A chapter of the catalogue and its place in its edition. */
    interface ChapterRow {
        Long getEditionId();

        String getAddress();

        Long getChapterId();

        Integer getOrdinal();
    }
}

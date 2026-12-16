package com.novelrealm.module.catalog.edition;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * The chapters of an edition as the reports of its sheet write them: a whole report in one statement, without the
 * entity of a chapter. The server holds no text: the app reads a chapter from its source.
 */
interface EditionChapterRepository extends Repository<EditionEntity, Long> {

    /** The chapters of the edition at these addresses, read on the unique key of an edition and an address. */
    @Query(value = """
            SELECT id AS id, chapter_number AS ordinal, source_number AS number, address AS address
            FROM chapters WHERE edition_id = :edition AND address = ANY (CAST(:addresses AS text[]))
            """, nativeQuery = true)
    List<ChapterKey> findAt(@Param("edition") long editionId, @Param("addresses") String[] addresses);

    /** How many chapters the edition holds, and the highest ordinal among them, 0 when it holds none. */
    @Query(value = """
            SELECT count(*) AS chapters, coalesce(max(chapter_number), 0) AS lastOrdinal
            FROM chapters WHERE edition_id = :edition
            """, nativeQuery = true)
    ExtentRow findExtent(@Param("edition") long editionId);

    /**
     * Stores the chapters, given as a JSON array of rows, and answers those stored. A chapter that takes an address or
     * an ordinal another chapter of the edition holds is left out, though the lock of the address of the edition keeps
     * two reports of it from writing together.
     */
    @Query(value = """
            INSERT INTO chapters (novel_id, edition_id, chapter_number, title, source_number, address, published_at,
                                  reported_by, listed_late, created_at)
            SELECT :novel, :edition, r.ordinal, r.title, CAST(r.number AS numeric), r.address,
                   CAST(r.published AS timestamptz), :reportedBy, r.late, LOCALTIMESTAMP
            FROM jsonb_to_recordset(CAST(:chapters AS jsonb))
                 AS r(ordinal int, title text, number text, address text, published text, late boolean)
            ORDER BY r.ordinal
            ON CONFLICT DO NOTHING
            RETURNING id AS id, chapter_number AS ordinal, source_number AS number, address AS address
            """, nativeQuery = true)
    List<ChapterKey> insert(@Param("novel") long novelId, @Param("edition") long editionId,
            @Param("chapters") String chapters, @Param("reportedBy") long reportedBy);

    /**
     * The chapters of each edition past a chapter id, at most {@code limit} per edition and {@code total} in all, the
     * editions in the order of the arrays and the chapters of each by id; the arrays give one edition and its chapter
     * id per index. The time a chapter was stored, kept in UTC without its zone, is read as such. Every chapter has an
     * address: the condition on it only lets the plan use the partial index {@code idx_chapters_edition_id}. One
     * statement reads every edition: the lateral join walks the index of an edition and an id once per edition, within
     * the one query.
     */
    @Query(value = """
            SELECT k.edition AS edition, c.id AS id, c.chapter_number AS ordinal, c.source_number AS number,
                   c.title AS title, c.address AS address, c.published_at AS published,
                   c.created_at AT TIME ZONE 'UTC' AS reported
            FROM unnest(CAST(:editions AS bigint[]), CAST(:after AS bigint[]))
                WITH ORDINALITY AS k(edition, after_id, ord)
            CROSS JOIN LATERAL (
                SELECT id, chapter_number, source_number, title, address, published_at, created_at FROM chapters
                WHERE edition_id = k.edition AND id > k.after_id AND address IS NOT NULL
                ORDER BY id
                LIMIT :limit) AS c
            ORDER BY k.ord, c.id
            LIMIT :total
            """, nativeQuery = true)
    List<ListedChapterRow> findChaptersAfterIds(@Param("editions") Long[] editionIds,
            @Param("after") Long[] chapterIds, @Param("limit") int limit, @Param("total") int total);

    interface ChapterKey {
        Long getId();

        Integer getOrdinal();

        @Nullable BigDecimal getNumber();

        String getAddress();
    }

    interface ExtentRow {
        long getChapters();

        int getLastOrdinal();
    }

    interface ListedChapterRow {
        Long getEdition();

        Long getId();

        Integer getOrdinal();

        @Nullable BigDecimal getNumber();

        String getTitle();

        String getAddress();

        @Nullable Instant getPublished();

        Instant getReported();
    }
}

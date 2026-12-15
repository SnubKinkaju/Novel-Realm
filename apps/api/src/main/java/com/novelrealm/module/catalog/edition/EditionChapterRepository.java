package com.novelrealm.module.catalog.edition;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * The chapters of an edition as the reports of its sheet write them: a whole report in one statement, without the
 * entity of a chapter, whose text a report does not carry. A chapter of the source is stored without text, the app
 * reading it from the source.
 */
interface EditionChapterRepository extends Repository<EditionEntity, Long> {

    /** The member of a chapter that no member's word stands for alone: no account has this id. */
    long NO_MEMBER = 0L;

    @Query(value = """
            SELECT id AS id, chapter_number AS ordinal, title AS title, source_number AS number, address AS address,
                   unconfirmed_by AS unconfirmedBy, listed_late AS listedLate
            FROM chapters WHERE edition_id = :edition
            """, nativeQuery = true)
    List<ChapterKey> findKeys(@Param("edition") long editionId);

    /**
     * Stores the chapters, given as a JSON array of rows, and answers those stored. A chapter that takes an address or
     * an ordinal another chapter of the edition holds, as a concurrent writer may have just stored, is left out.
     *
     * @param unconfirmedBy the member whose report alone vouches for the chapters, {@link #NO_MEMBER} when they need no
     *                      other
     */
    @Query(value = """
            INSERT INTO chapters (novel_id, edition_id, chapter_number, title, content, source_number, address,
                                  published_at, unconfirmed_by, listed_late, created_at, updated_at)
            SELECT :novel, :edition, r.ordinal, r.title, '', CAST(r.number AS numeric), r.address,
                   CAST(r.published AS timestamptz), NULLIF(:unconfirmedBy, 0), r.late, LOCALTIMESTAMP,
                   LOCALTIMESTAMP
            FROM jsonb_to_recordset(CAST(:chapters AS jsonb))
                 AS r(ordinal int, title text, number text, address text, published text, late boolean)
            ORDER BY r.ordinal
            ON CONFLICT DO NOTHING
            RETURNING id AS id, chapter_number AS ordinal, title AS title, source_number AS number,
                      address AS address, unconfirmed_by AS unconfirmedBy, listed_late AS listedLate
            """, nativeQuery = true)
    List<ChapterKey> insert(@Param("novel") long novelId, @Param("edition") long editionId,
            @Param("chapters") String chapters, @Param("unconfirmedBy") long unconfirmedBy);

    @Modifying
    @Query(value = """
            UPDATE chapters SET unconfirmed_by = NULL, updated_at = LOCALTIMESTAMP
            WHERE edition_id = :edition AND id = ANY (CAST(:ids AS bigint[])) AND unconfirmed_by IS NOT NULL
            """, nativeQuery = true)
    int confirm(@Param("edition") long editionId, @Param("ids") Long[] ids);

    /**
     * Writes again chapters of the edition that the report of one member alone vouched for, as another member listed
     * them, given as a JSON array of rows: they stand on that member's word now, or on nobody's alone for
     * {@link #NO_MEMBER}.
     */
    @Modifying
    @Query(value = """
            UPDATE chapters c
            SET title = r.title, source_number = CAST(r.number AS numeric),
                published_at = CAST(r.published AS timestamptz), unconfirmed_by = NULLIF(:unconfirmedBy, 0),
                updated_at = LOCALTIMESTAMP
            FROM jsonb_to_recordset(CAST(:chapters AS jsonb)) AS r(id bigint, title text, number text, published text)
            WHERE c.id = r.id AND c.edition_id = :edition AND c.unconfirmed_by IS NOT NULL
            """, nativeQuery = true)
    int revise(@Param("edition") long editionId, @Param("chapters") String chapters,
            @Param("unconfirmedBy") long unconfirmedBy);

    @Modifying
    @Query(value = "DELETE FROM chapters WHERE edition_id = :edition AND unconfirmed_by IS NOT NULL",
            nativeQuery = true)
    int deleteUnconfirmed(@Param("edition") long editionId);

    /** Gives their address to chapters stored without one, and their publication date when they have none. */
    @Modifying
    @Query(value = """
            UPDATE chapters c
            SET address = l.address, published_at = coalesce(c.published_at, CAST(l.published AS timestamptz)),
                updated_at = LOCALTIMESTAMP
            FROM unnest(CAST(:ids AS bigint[]), CAST(:addresses AS text[]), CAST(:published AS text[]))
                 AS l(id, address, published)
            WHERE c.id = l.id AND c.edition_id = :edition AND c.address IS NULL
            """, nativeQuery = true)
    int link(@Param("edition") long editionId, @Param("ids") Long[] ids, @Param("addresses") String[] addresses,
            @Param("published") @Nullable String[] published);

    /**
     * The chapters of each edition numbered after a chapter number, at most {@code limit} per edition, in the order of
     * their numbers; the arrays give one edition and its number per index. A chapter the report of another member alone
     * vouches for is left out. The unique key of an edition and a chapter number reads each edition from that number
     * on, in that order.
     */
    @Query(value = """
            SELECT k.edition AS edition, c.id AS id, c.chapter_number AS ordinal, c.source_number AS number,
                   c.title AS title, c.address AS address, c.published_at AS published
            FROM unnest(CAST(:editions AS bigint[]), CAST(:after AS int[])) AS k(edition, after_number)
            CROSS JOIN LATERAL (
                SELECT id, chapter_number, source_number, title, address, published_at FROM chapters
                WHERE edition_id = k.edition AND chapter_number > k.after_number
                  AND (unconfirmed_by IS NULL OR unconfirmed_by = :member)
                ORDER BY chapter_number
                LIMIT :limit) AS c
            ORDER BY k.edition, c.chapter_number
            """, nativeQuery = true)
    List<NewChapterRow> findChaptersAfter(@Param("member") long memberId, @Param("editions") Long[] editionIds,
            @Param("after") Integer[] chapterNumbers, @Param("limit") int limit);

    interface ChapterKey {
        Long getId();

        Integer getOrdinal();

        String getTitle();

        @Nullable BigDecimal getNumber();

        @Nullable String getAddress();

        @Nullable Long getUnconfirmedBy();

        Boolean getListedLate();
    }

    interface NewChapterRow {
        Long getEdition();

        Long getId();

        Integer getOrdinal();

        @Nullable BigDecimal getNumber();

        String getTitle();

        @Nullable String getAddress();

        @Nullable Instant getPublished();
    }
}

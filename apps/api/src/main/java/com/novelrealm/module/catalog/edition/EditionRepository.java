package com.novelrealm.module.catalog.edition;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface EditionRepository extends JpaRepository<EditionEntity, Long> {

    /** The editions of a work: those stored with it first, then those merges brought in, each in the order stored. */
    @Query("select e from EditionEntity e where e.novelId = :novelId order by e.mergedAt asc nulls first, e.id asc")
    List<EditionEntity> findAllOfWork(@Param("novelId") Long novelId);

    @Modifying
    @Query("update EditionEntity e set e.novelId = :kept, e.mergedAt = :mergedAt where e.novelId = :absorbed")
    int moveToWork(@Param("absorbed") Long absorbedNovelId, @Param("kept") Long keptNovelId,
            @Param("mergedAt") Instant mergedAt);

    Optional<EditionEntity> findFirstByNovelIdAndSourceOrderByIdAsc(Long novelId, String source);

    Optional<EditionEntity> findBySourceAndAddress(String source, String address);

    /**
     * Waits for the lock of an address of a source, held until the transaction ends. The two-key form of the advisory
     * locks keeps these apart from the one-key lock of the ingestion.
     */
    @Query(value = """
            SELECT count(*) FROM (SELECT pg_advisory_xact_lock(:space, hashtext(CAST(:source AS text) || ' '
                                                                               || CAST(:address AS text)))) AS held
            """, nativeQuery = true)
    long lockAddress(@Param("space") int space, @Param("source") String source, @Param("address") String address);

    /** The editions at these pairs of a source and an address, the arrays giving one pair per index. */
    @Query(value = """
            SELECT e.source AS source, e.address AS address, e.novel_id AS work, e.id AS edition,
                   (SELECT coalesce(avg(CAST(r.rating AS double precision)), 0)
                    FROM review r WHERE r.novel_id = e.novel_id) AS rating,
                   (SELECT count(*) FROM review r WHERE r.novel_id = e.novel_id) AS ratings,
                   (SELECT count(*) FROM library_entry l WHERE l.novel_id = e.novel_id) AS readers
            FROM novel_editions e
            JOIN unnest(CAST(:sources AS text[]), CAST(:addresses AS text[])) AS k(source, address)
              ON e.source = k.source AND e.address = k.address
            ORDER BY e.id
            """, nativeQuery = true)
    List<KnownRow> findKnown(@Param("sources") String[] sources, @Param("addresses") String[] addresses);

    interface KnownRow {
        String getSource();

        String getAddress();

        Long getWork();

        Long getEdition();

        double getRating();

        long getRatings();

        long getReaders();
    }
}

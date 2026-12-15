package com.novelrealm.module.catalog.novel;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.novelrealm.module.catalog.novel.NovelCatalogService.SearchCriteria;

interface NovelRepository extends JpaRepository<NovelEntity, Long> {

    Optional<NovelEntity> findBySlug(String slug);

    Optional<NovelEntity> findBySourceAndSourceId(String source, Long sourceId);

    List<NovelEntity> findAllBySource(String source);

    boolean existsBySlug(String slug);

    @EntityGraph(attributePaths = "genres")
    Optional<NovelEntity> findWithGenresById(Long id);

    /** The novels of these ids, locked until the transaction ends, the lowest id first. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select n from NovelEntity n where n.id in :ids order by n.id")
    List<NovelEntity> lockAllById(@Param("ids") Collection<Long> ids);

    String FILTERS = """
            FROM novels n
            CROSS JOIN (SELECT lower(regexp_replace(normalize(CAST(:#{#criteria.pattern()} AS text), NFD),
                               '[\\u0300-\\u036f]', '', 'g')) AS words) q
            WHERE (q.words IS NULL
                   OR lower(regexp_replace(normalize(n.title, NFD), '[\\u0300-\\u036f]', '', 'g')) LIKE q.words
                   OR lower(regexp_replace(normalize(n.author, NFD), '[\\u0300-\\u036f]', '', 'g')) LIKE q.words)
              AND (CAST(:#{#criteria.statusName()} AS text) IS NULL
                   OR n.status = CAST(:#{#criteria.statusName()} AS text))
              AND (cardinality(CAST(:#{#criteria.genres()} AS bigint[])) = 0 OR EXISTS
                   (SELECT 1 FROM novel_genre g WHERE g.novel_id = n.id
                    AND g.genre_id = ANY(CAST(:#{#criteria.genres()} AS bigint[]))))
              AND cardinality(CAST(:#{#criteria.requiredGenres()} AS bigint[])) =
                  (SELECT count(*) FROM novel_genre g WHERE g.novel_id = n.id
                   AND g.genre_id = ANY(CAST(:#{#criteria.requiredGenres()} AS bigint[])))
              AND NOT EXISTS (SELECT 1 FROM novel_genre g WHERE g.novel_id = n.id
                              AND g.genre_id = ANY(CAST(:#{#criteria.excludedGenres()} AS bigint[])))
            """;

    String READERS = "(SELECT count(*) FROM library_entry l WHERE l.novel_id = n.id)";
    String AVERAGE_RATING = "coalesce((SELECT avg(r.rating) FROM review r WHERE r.novel_id = n.id), 0)";
    String RATINGS = "(SELECT count(*) FROM review r WHERE r.novel_id = n.id)";
    String ASCENDING = " AND :direction = 'asc' THEN ";
    String DESCENDING = " AND :direction = 'desc' THEN ";

    /** The creation date and the ID break ties in the direction asked, which keeps every order stable across pages. */
    String ORDER = "ORDER BY "
            + "CASE WHEN :ordering = 'title'" + ASCENDING + "n.title END ASC, "
            + "CASE WHEN :ordering = 'title'" + DESCENDING + "n.title END DESC, "
            + "CASE WHEN :ordering = 'popularity'" + ASCENDING + READERS + " END ASC, "
            + "CASE WHEN :ordering = 'popularity'" + DESCENDING + READERS + " END DESC, "
            + "CASE WHEN :ordering = 'rating'" + ASCENDING + AVERAGE_RATING + " END ASC, "
            + "CASE WHEN :ordering = 'rating'" + DESCENDING + AVERAGE_RATING + " END DESC, "
            + "CASE WHEN :ordering = 'rating'" + ASCENDING + RATINGS + " END ASC, "
            + "CASE WHEN :ordering = 'rating'" + DESCENDING + RATINGS + " END DESC, "
            + "CASE WHEN :direction = 'asc' THEN n.created_at END ASC, "
            + "CASE WHEN :direction = 'asc' THEN n.id END ASC, "
            + "n.created_at DESC, n.id DESC";

    /**
     * The ordering is {@code recent}, {@code title}, {@code popularity} or {@code rating}, and the direction
     * {@code asc} or {@code desc}.
     */
    @Query(value = "SELECT n.* " + FILTERS + ORDER, countQuery = "SELECT count(*) " + FILTERS, nativeQuery = true)
    Page<NovelEntity> search(@Param("criteria") SearchCriteria criteria, @Param("ordering") String ordering,
            @Param("direction") String direction, Pageable pageable);

    /** The average rating of a novel, 0 while it has no review, and its number of reviews. */
    @Query(value = """
            SELECT COALESCE(AVG(CAST(r.rating AS double precision)), 0) AS average, COUNT(*) AS count
            FROM review r
            WHERE r.novel_id = :novelId
            """, nativeQuery = true)
    RatingProjection rating(@Param("novelId") Long novelId);

    interface RatingProjection {
        double getAverage();

        long getCount();
    }
}

package com.novelrealm.module.catalog.novel;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface NovelRepository extends JpaRepository<NovelEntity, Long> {

    Optional<NovelEntity> findBySlug(String slug);

    Optional<NovelEntity> findBySourceAndSourceId(String source, Long sourceId);

    List<NovelEntity> findAllBySource(String source);

    boolean existsBySlug(String slug);

    @EntityGraph(attributePaths = "genres")
    Optional<NovelEntity> findWithGenresById(Long id);

    /**
     * The catalogue filtered by every criterion that is not null, sorted by the {@link Pageable}. The service lowers
     * the pattern and wraps it in {@code %}: a {@code CONCAT} here would leave PostgreSQL unable to type a null
     * parameter.
     */
    @Query("""
            SELECT n FROM NovelEntity n
            WHERE (:pattern IS NULL OR LOWER(n.title) LIKE :pattern OR LOWER(n.author) LIKE :pattern)
              AND (:status IS NULL OR n.status = :status)
              AND (:genreId IS NULL OR EXISTS (SELECT 1 FROM n.genres g WHERE g.id = :genreId))
            """)
    Page<NovelEntity> search(@Param("pattern") String pattern,
            @Param("status") NovelStatus status,
            @Param("genreId") Long genreId,
            Pageable pageable);

    /**
     * The filters of {@link #search} in SQL: the sorts and the rating below read {@code library_entry} and
     * {@code review}, tables other modules own, without their entities. The {@code CAST}s give a type to the null
     * parameters, which PostgreSQL cannot infer.
     */
    String NATIVE_FILTERS = """
            FROM novels n
            WHERE (CAST(:pattern AS text) IS NULL OR LOWER(n.title) LIKE :pattern OR LOWER(n.author) LIKE :pattern)
              AND (CAST(:status AS text) IS NULL OR n.status = CAST(:status AS text))
              AND (CAST(:genreId AS bigint) IS NULL
                   OR EXISTS (SELECT 1 FROM novel_genre g WHERE g.novel_id = n.id AND g.genre_id = :genreId))
            """;

    /** The filtered catalogue, the novels in the most libraries first, then the newest. */
    @Query(value = "SELECT n.* " + NATIVE_FILTERS + """
            ORDER BY (SELECT COUNT(*) FROM library_entry le WHERE le.novel_id = n.id) DESC, n.created_at DESC
            """,
            countQuery = "SELECT COUNT(*) " + NATIVE_FILTERS,
            nativeQuery = true)
    Page<NovelEntity> searchByPopularity(@Param("pattern") String pattern,
            @Param("status") String status,
            @Param("genreId") Long genreId,
            Pageable pageable);

    /**
     * The filtered catalogue, the best average rating first. Without the {@code COALESCE}, PostgreSQL would put the
     * unrated novels first, a null coming before any value in a descending sort. The number of reviews breaks the
     * ties: 5.0 over thirty reviews comes before 5.0 over one.
     */
    @Query(value = "SELECT n.* " + NATIVE_FILTERS + """
            ORDER BY COALESCE((SELECT AVG(r.rating) FROM review r WHERE r.novel_id = n.id), 0) DESC,
                     (SELECT COUNT(*) FROM review r2 WHERE r2.novel_id = n.id) DESC,
                     n.created_at DESC
            """,
            countQuery = "SELECT COUNT(*) " + NATIVE_FILTERS,
            nativeQuery = true)
    Page<NovelEntity> searchByRating(@Param("pattern") String pattern,
            @Param("status") String status,
            @Param("genreId") Long genreId,
            Pageable pageable);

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

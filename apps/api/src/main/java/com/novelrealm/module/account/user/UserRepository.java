package com.novelrealm.module.account.user;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<UserEntity, Long> {

    @Query(value = "SELECT id FROM users WHERE id = :id FOR NO KEY UPDATE", nativeQuery = true)
    @Nullable Long lockIdentity(@Param("id") Long id);

    @Query(value = "SELECT id FROM users WHERE id = :id AND deleted_at IS NULL FOR NO KEY UPDATE", nativeQuery = true)
    @Nullable Long lockWriter(@Param("id") Long id);

    @Query(value = "SELECT id FROM users WHERE lower(email) = lower(:email) FOR NO KEY UPDATE", nativeQuery = true)
    Optional<Long> lockWriterByEmail(@Param("email") String email);

    /**
     * Serialize departures before taking the row lock. Two private members can follow each other, so each would
     * otherwise need a key share on the row the other locked. FOR UPDATE also waits for pending mentions.
     */
    @Query(value = """
            WITH gate AS MATERIALIZED (SELECT pg_advisory_xact_lock(hashtextextended('account deletion', 0)))
            SELECT u.id FROM gate CROSS JOIN users u WHERE lower(u.email) = lower(:email) FOR UPDATE OF u
            """, nativeQuery = true)
    Optional<Long> lockForDeletion(@Param("email") String email);

    @Query(value = "SELECT id FROM users WHERE id IN (:ids) ORDER BY id FOR KEY SHARE", nativeQuery = true)
    List<Long> lockMentionTargets(@Param("ids") Collection<Long> ids);

    @Query("SELECT u FROM UserEntity u WHERE lower(u.email) = lower(:email)")
    Optional<UserEntity> findByEmail(String email);

    /** Read on every authenticated request, hence the one column rather than the whole account. */
    @Query("SELECT u.sessionsValidFrom FROM UserEntity u WHERE lower(u.email) = lower(:email)")
    Optional<Instant> findSessionsValidFromByEmail(String email);

    default boolean existsByEmail(String email) {
        return findByEmail(email).isPresent();
    }

    /** Whether a member goes by this pseudo, whatever its case: two members never share one. */
    boolean existsByPseudoIgnoreCase(String pseudo);

    /** Whether a member other than {@code id} goes by this pseudo, whatever its case. */
    boolean existsByPseudoIgnoreCaseAndIdNot(String pseudo, Long id);

    @Query(value = """
            SELECT u.* FROM users u JOIN users v ON lower(v.email) = lower(:email)
            WHERE u.id = :id AND u.deleted_at IS NULL AND social_can_read(v.id, u.id)
            """, nativeQuery = true)
    Optional<UserEntity> visibleProfile(String email, Long id);

    @Query(value = """
            SELECT u.* FROM users u WHERE u.id IN (:ids) AND u.deleted_at IS NULL AND NOT social_hidden(:viewer, u.id)
                AND (:writing = false OR NOT social_hidden(u.id, :viewer))
            """, nativeQuery = true)
    List<UserEntity> visibleMentions(Collection<Long> ids, @Nullable Long viewer, boolean writing);

    /** The members {@code social_hidden(:viewer, member)} holds for, read once rather than per row of a discussion. */
    @Query(value = """
            SELECT member_id FROM social_restriction WHERE owner_id = :viewer
            UNION SELECT owner_id FROM social_restriction WHERE member_id = :viewer AND kind = 'BLOCK'
            UNION SELECT member_id FROM social_report WHERE reporter_id = :viewer AND kind = 'MEMBER'
            """, nativeQuery = true)
    List<Long> hiddenFrom(@Param("viewer") Long viewer);

    @Query(value = "SELECT social_blocked(:member, :other)", nativeQuery = true)
    boolean blocked(@Param("member") Long member, @Param("other") Long other);

    default List<UserEntity> findMentionCandidates(String query, List<Long> closestFirst, Long excludedId, int limit) {
        String pattern = query.strip()
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");

        return searchMentionCandidates(pattern, closestFirst.toArray(Long[]::new), excludedId, limit);
    }

    /** Clients highlight matches using the same canonical decomposition and combining-mark removal. */
    @Query(value = """
            SELECT u.* FROM users u
            CROSS JOIN LATERAL (
                SELECT regexp_replace(normalize(u.pseudo, NFD), '[\\u0300-\\u036f]', '', 'g') AS plain) p
            CROSS JOIN LATERAL (
                SELECT lower(p.plain) AS name,
                       ' ' || lower(regexp_replace(regexp_replace(p.plain, '([a-z0-9])([A-Z])', '\\1 \\2', 'g'),
                                                   '\\W+|_+', ' ', 'g')) AS words,
                       lower(regexp_replace(normalize(:pattern, NFD), '[\\u0300-\\u036f]', '', 'g')) AS query,
                       array_position(CAST(:closest AS bigint[]), u.id) AS closeness) f
            WHERE u.id <> :excludedId AND u.deleted_at IS NULL AND NOT social_hidden(:excludedId, u.id)
              AND CASE WHEN f.query = '' THEN f.closeness IS NOT NULL
                       ELSE f.name LIKE '%' || f.query || '%' ESCAPE '\\' END
            ORDER BY CASE WHEN f.name LIKE f.query || '%' ESCAPE '\\' THEN 0
                          WHEN f.words LIKE '% ' || f.query || '%' ESCAPE '\\' THEN 1
                          ELSE 2 END,
                     f.closeness NULLS LAST,
                     f.name,
                     u.id
            LIMIT :limit
            """, nativeQuery = true)
    List<UserEntity> searchMentionCandidates(
            @Param("pattern") String pattern,
            @Param("closest") Long[] closestFirst,
            @Param("excludedId") Long excludedId,
            @Param("limit") int limit);

    /** Files still needed by publications, including private posts and those a moderator may restore. */
    @Query(value = """
            SELECT url FROM social_media WHERE owner_id = :owner AND post_id IS NOT NULL
            UNION ALL
            SELECT c.photo_url FROM social_post p JOIN quote_card c ON c.quote_id = p.quote_id
            WHERE p.author_id = :owner AND c.photo_url IS NOT NULL
            """, nativeQuery = true)
    List<String> publishedFiles(@Param("owner") Long owner);
}

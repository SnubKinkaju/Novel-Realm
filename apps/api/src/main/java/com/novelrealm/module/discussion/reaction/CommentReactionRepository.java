package com.novelrealm.module.discussion.reaction;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.novelrealm.module.discussion.message.SourceKind;

interface CommentReactionRepository extends JpaRepository<CommentReactionEntity, Long> {

    List<CommentReactionEntity> findBySourceKindAndSourceIdIn(SourceKind sourceKind, Collection<Long> sourceIds);

    List<CommentReactionEntity> findBySourceKindAndSourceIdOrderByCreatedAtDescIdDesc(
            SourceKind sourceKind, Long sourceId);

    /** Every emoji the reader put on the message: the service compares them, as a legacy form may be stored. */
    List<CommentReactionEntity> findBySourceKindAndSourceIdAndUserId(SourceKind sourceKind, Long sourceId, Long userId);

    void deleteBySourceKindAndSourceIdIn(SourceKind sourceKind, Collection<Long> sourceIds);

    /**
     * The most recent reactions of a reader, on comments and on passages, newest first. The passage reactions belong
     * to the passage module and are read in SQL, as a query across modules does.
     */
    @Query(nativeQuery = true, value = """
            SELECT uses.emoji AS emoji, uses.created_at AS createdAt
            FROM (
                SELECT emoji, created_at FROM comment_reaction WHERE user_id = :userId
                UNION ALL
                SELECT emoji, created_at FROM passage_annotation
                WHERE user_id = :userId AND kind = 'REACTION' AND emoji IS NOT NULL
            ) AS uses
            ORDER BY uses.created_at DESC
            LIMIT :limit
            """)
    List<ReactionUseProjection> findRecentUses(@Param("userId") Long userId, @Param("limit") int limit);

    /** One reaction of a reader: its emoji and when it was put. */
    interface ReactionUseProjection {

        String getEmoji();

        Instant getCreatedAt();
    }
}

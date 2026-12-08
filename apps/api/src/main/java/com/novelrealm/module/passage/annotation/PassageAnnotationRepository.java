package com.novelrealm.module.passage.annotation;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.Anchor;

/**
 * The comments and reactions on the passages of the chapters. A passage is the pair of a block index and a text hash,
 * not the index alone: two annotations on the same index may aim at different texts when the chapter was ingested
 * again between them, so the counts group by both and the service resolves each anchor.
 */
public interface PassageAnnotationRepository extends JpaRepository<PassageAnnotationEntity, Long> {

    @Query("""
            select a.blockIndex as blockIndex,
                   a.textHash   as textHash,
                   a.emoji      as emoji,
                   count(a)     as total,
                   sum(case when a.userId = :userId then 1 else 0 end) as mine
            from PassageAnnotationEntity a
            where a.chapterId = :chapterId
              and a.kind = com.novelrealm.module.passage.annotation.PassageAnnotationKind.REACTION
              and a.userId not in :hidden
            group by a.blockIndex, a.textHash, a.emoji
            """)
    List<ReactionTallyProjection> tallyReactions(@Param("chapterId") Long chapterId, @Param("userId") Long userId,
            @Param("hidden") Collection<Long> hidden);

    /** The comments the reader sees, as the threads show them: a reply under a root of a hidden author goes with it. */
    @Query("""
            select a.blockIndex as blockIndex,
                   a.textHash   as textHash,
                   count(a)     as total
            from PassageAnnotationEntity a left join a.parent root
            where a.chapterId = :chapterId
              and a.kind = com.novelrealm.module.passage.annotation.PassageAnnotationKind.COMMENT
              and a.userId not in :hidden
              and (root is null or root.userId not in :hidden)
            group by a.blockIndex, a.textHash
            """)
    List<CommentTallyProjection> tallyComments(
            @Param("chapterId") Long chapterId, @Param("hidden") Collection<Long> hidden);

    /**
     * The thread of a passage the reader sees, oldest first: a root of a hidden author goes with its replies. It is
     * looked up by text hash, since the index shifts when the chapter is ingested again; the service then sets aside the
     * threads of identical blocks elsewhere in the chapter.
     */
    @Query("""
            select a from PassageAnnotationEntity a left join a.parent root
            where a.chapterId = :chapterId
              and a.textHash = :textHash
              and a.kind = com.novelrealm.module.passage.annotation.PassageAnnotationKind.COMMENT
              and a.userId not in :hidden
              and (root is null or root.userId not in :hidden)
            order by a.createdAt asc
            """)
    List<PassageAnnotationEntity> findThread(@Param("chapterId") Long chapterId, @Param("textHash") String textHash,
            @Param("hidden") Collection<Long> hidden);

    /**
     * The reactions of the reader, every emoji, on every block of the chapter holding this text. Identical blocks
     * share the hash, and an anchor written before the chapter was ingested again may hold another index, so the
     * service keeps those that resolve to the block the reader tapped. The emoji is compared there too: a row stored
     * before the emojis were qualified may hold {@code ❤} where the reader now sends {@code ❤️}.
     */
    @Query("""
            select a from PassageAnnotationEntity a
            where a.chapterId = :#{#anchor.chapterId()}
              and a.textHash = :#{#anchor.textHash()}
              and a.userId = :userId
              and a.kind = com.novelrealm.module.passage.annotation.PassageAnnotationKind.REACTION
            """)
    List<PassageAnnotationEntity> findReactions(@Param("anchor") Anchor anchor, @Param("userId") Long userId);

    boolean existsByUserIdAndKindAndCreatedAtAfter(Long userId, PassageAnnotationKind kind, Instant since);

    @Query("select a.id from PassageAnnotationEntity a where a.parent.id = :rootId")
    List<Long> findReplyIds(@Param("rootId") Long rootId);

    List<PassageAnnotationEntity> findByUserIdAndKindOrderByCreatedAtDesc(
            Long userId, PassageAnnotationKind kind, Pageable pageable);

    long countByUserIdAndKind(Long userId, PassageAnnotationKind kind);

    Optional<PassageAnnotationEntity> findByIdAndUserId(Long id, Long userId);

    Optional<PassageAnnotationEntity> findByIdAndKind(Long id, PassageAnnotationKind kind);

    interface ReactionTallyProjection {
        int getBlockIndex();

        String getTextHash();

        String getEmoji();

        long getTotal();

        /** 1 when the reader put this emoji, 0 otherwise: one row at most per reader, anchor and emoji. */
        long getMine();
    }

    interface CommentTallyProjection {
        int getBlockIndex();

        String getTextHash();

        long getTotal();
    }
}

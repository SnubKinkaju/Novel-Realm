package com.novelrealm.module.discussion.reaction;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

import com.novelrealm.module.discussion.message.SourceKind;

interface CommentReactionRepository extends JpaRepository<CommentReactionEntity, Long> {

    List<CommentReactionEntity> findBySourceKindAndSourceIdIn(SourceKind sourceKind, Collection<Long> sourceIds);

    Optional<CommentReactionEntity> findBySourceKindAndSourceIdAndUserIdAndEmoji(
            SourceKind sourceKind, Long sourceId, Long userId, String emoji);

    void deleteBySourceKindAndSourceIdIn(SourceKind sourceKind, Collection<Long> sourceIds);
}

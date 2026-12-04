package com.novelrealm.module.discussion.vote;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

import com.novelrealm.module.discussion.message.SourceKind;

interface CommentVoteRepository extends JpaRepository<CommentVoteEntity, Long> {

    List<CommentVoteEntity> findBySourceKindAndSourceIdIn(SourceKind sourceKind, Collection<Long> sourceIds);

    Optional<CommentVoteEntity> findBySourceKindAndSourceIdAndUserId(
            SourceKind sourceKind, Long sourceId, Long userId);

    void deleteBySourceKindAndSourceIdIn(SourceKind sourceKind, Collection<Long> sourceIds);
}

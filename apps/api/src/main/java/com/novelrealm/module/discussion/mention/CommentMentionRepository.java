package com.novelrealm.module.discussion.mention;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

import com.novelrealm.module.discussion.message.SourceKind;

interface CommentMentionRepository extends JpaRepository<CommentMentionEntity, Long> {

    List<CommentMentionEntity> findBySourceKindAndSourceIdIn(SourceKind sourceKind, Collection<Long> sourceIds);

    void deleteBySourceKindAndSourceIdIn(SourceKind sourceKind, Collection<Long> sourceIds);
}

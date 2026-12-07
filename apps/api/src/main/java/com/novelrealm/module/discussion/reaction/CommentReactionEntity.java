package com.novelrealm.module.discussion.reaction;

import java.time.Instant;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import com.novelrealm.module.discussion.message.SourceKind;

/**
 * An emoji a reader put on a message. A reader may put several, each once: the table is unique on the message, the
 * user and the emoji. A message lives in one of two tables, so no foreign key ties the row to it.
 */
@Entity
@Table(name = "comment_reaction")
class CommentReactionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private @Nullable Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_kind", nullable = false, length = 20)
    private SourceKind sourceKind;

    @Column(name = "source_id", nullable = false)
    private Long sourceId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false, length = 16)
    private String emoji;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected CommentReactionEntity() {
    }

    CommentReactionEntity(SourceKind sourceKind, Long sourceId, Long userId, String emoji) {
        this.sourceKind = sourceKind;
        this.sourceId = sourceId;
        this.userId = userId;
        this.emoji = emoji;
        this.createdAt = Instant.now();
    }

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
    }

    Long getSourceId() {
        return sourceId;
    }

    Long getUserId() {
        return userId;
    }

    String getEmoji() {
        return emoji;
    }
}

package com.novelrealm.module.notification.bell;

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

import org.hibernate.annotations.Generated;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.generator.EventType;

import com.novelrealm.module.discussion.message.MessagePostedEvent;
import com.novelrealm.module.discussion.message.SourceKind;

/**
 * A notification of the bell. It tells what happened rather than follows the current state: its excerpt is frozen,
 * and its block index is the one displayed at the time, which a later ingestion of the chapter may shift.
 */
@Entity
@Table(name = "notification")
@SQLRestriction("not social_hidden(user_id, actor_id)")
class NotificationEntity {

    static final int MAX_EXCERPT_LENGTH = 200;

    /** A message without text is a GIF alone. */
    static final String GIF_ONLY_EXCERPT = "GIF";

    private static final String ELLIPSIS = "…";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // The order of the bell and the cursor of the clients, drawn from notification_seq by the database.
    @Generated(event = EventType.INSERT)
    @Column(insertable = false, updatable = false, nullable = false)
    private Long seq;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private NotificationType type;

    @Column(name = "actor_id")
    private Long actorId;

    @Column(name = "novel_id")
    private Long novelId;

    @Column(name = "chapter_id")
    private Long chapterId;

    @Enumerated(EnumType.STRING)
    @Column(name = "comment_kind", length = 20)
    private SourceKind commentKind;

    // No foreign key: the message lives in the table its kind names.
    @Column(name = "comment_id")
    private Long commentId;

    @Column(name = "block_index")
    private Integer blockIndex;

    @Column(length = MAX_EXCERPT_LENGTH)
    private String excerpt;

    @Column(name = "is_read", nullable = false)
    private boolean read;

    // The reactions grouped on a message, or the chapters of an ingestion run; 1 for a reply or a mention.
    @Column(name = "event_count", nullable = false)
    private int eventCount = 1;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected NotificationEntity() {
    }

    /** A reply or a mention: the author of the message is the actor. */
    NotificationEntity(NotificationType type, Long recipientId, Long novelId, MessagePostedEvent message) {
        this(type, recipientId, message.authorId(), novelId, message);
    }

    private NotificationEntity(
            NotificationType type, Long recipientId, Long actorId, Long novelId, MessagePostedEvent message) {
        this.userId = recipientId;
        this.type = type;
        this.actorId = actorId;
        this.novelId = novelId;
        this.chapterId = message.chapterId();
        this.commentKind = message.kind();
        this.commentId = message.messageId();
        this.blockIndex = message.blockIndex();
        this.excerpt = excerptOf(message.body());
    }

    /** The first reaction of a group on a message of the recipient, whose excerpt is that message. */
    static NotificationEntity reaction(Long reactorId, Long novelId, MessagePostedEvent reactedTo) {
        return new NotificationEntity(NotificationType.REACTION, reactedTo.authorId(), reactorId, novelId, reactedTo);
    }

    /** New chapters of a novel: no actor, and the chapter is the first of the run. */
    static NotificationEntity newChapters(Long recipientId, Long novelId, Long firstChapterId, int chapterCount) {
        NotificationEntity notification = new NotificationEntity();
        notification.userId = recipientId;
        notification.type = NotificationType.NEW_CHAPTER;
        notification.novelId = novelId;
        notification.chapterId = firstChapterId;
        notification.eventCount = chapterCount;

        return notification;
    }

    static String excerptOf(String body) {
        String stripped = body == null ? "" : body.strip();

        if (stripped.isEmpty()) {
            return GIF_ONLY_EXCERPT;
        }

        if (stripped.length() <= MAX_EXCERPT_LENGTH) {
            return stripped;
        }

        return stripped.substring(0, MAX_EXCERPT_LENGTH - ELLIPSIS.length()) + ELLIPSIS;
    }

    void markRead() {
        this.read = true;
    }

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
        this.updatedAt = createdAt;
    }

    Long getId() {
        return id;
    }

    Long getSeq() {
        return seq;
    }

    Long getUserId() {
        return userId;
    }

    NotificationType getType() {
        return type;
    }

    Long getActorId() {
        return actorId;
    }

    Long getNovelId() {
        return novelId;
    }

    Long getChapterId() {
        return chapterId;
    }

    SourceKind getCommentKind() {
        return commentKind;
    }

    Long getCommentId() {
        return commentId;
    }

    Integer getBlockIndex() {
        return blockIndex;
    }

    String getExcerpt() {
        return excerpt;
    }

    boolean isRead() {
        return read;
    }

    int getEventCount() {
        return eventCount;
    }

    Instant getCreatedAt() {
        return createdAt;
    }
}

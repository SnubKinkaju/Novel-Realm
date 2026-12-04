package com.novelrealm.module.discussion.comment;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

/**
 * A message under a chapter. Threads are one level deep: {@code parent} is null for a message that opens a thread, and
 * otherwise always a root, never a reply, which the service ensures.
 *
 * <p>A message is soft-deleted by its author: its row stays, so that the replies keep their thread, and it shows as a
 * tombstone while live replies remain.
 */
@Entity
@Table(name = "chapter_comment")
public class ChapterCommentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "chapter_id", nullable = false)
    private Long chapterId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_id")
    private ChapterCommentEntity parent;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String body;

    @Column(name = "gif_url", length = 500)
    private String gifUrl;

    @Column(name = "gif_preview_url", length = 500)
    private String gifPreviewUrl;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    protected ChapterCommentEntity() {
    }

    public ChapterCommentEntity(Long chapterId, Long userId, ChapterCommentEntity parent, String body) {
        this.chapterId = chapterId;
        this.userId = userId;
        this.parent = parent;
        this.body = body;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public void attachGif(String gifUrl, String gifPreviewUrl) {
        this.gifUrl = gifUrl;
        this.gifPreviewUrl = gifPreviewUrl;
    }

    public void softDelete() {
        this.deletedAt = Instant.now();
    }

    public boolean isDeleted() {
        return deletedAt != null;
    }

    public boolean isRoot() {
        return parent == null;
    }

    public Long getId() {
        return id;
    }

    public Long getChapterId() {
        return chapterId;
    }

    public Long getUserId() {
        return userId;
    }

    public ChapterCommentEntity getParent() {
        return parent;
    }

    public String getBody() {
        return body;
    }

    public void setBody(String body) {
        this.body = body;
    }

    public String getGifUrl() {
        return gifUrl;
    }

    public String getGifPreviewUrl() {
        return gifPreviewUrl;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}

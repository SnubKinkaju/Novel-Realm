package com.novelrealm.module.reading.progress;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

/**
 * Where a reader stands in a chapter: read or not, the scroll position, and the time of the latest change, which the
 * history and the reading days use. The pair (user, chapter) is the key.
 */
@Entity
@Table(name = "chapter_progress")
@IdClass(ChapterProgressId.class)
class ChapterProgressEntity {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @Id
    @Column(name = "chapter_id")
    private Long chapterId;

    @Column(name = "is_read", nullable = false)
    private boolean read;

    @Column(name = "scroll_position", nullable = false)
    private int scrollPosition;

    @Column(name = "read_at", nullable = false)
    private Instant readAt;

    @Column(name = "last_opened_at")
    private @Nullable Instant lastOpenedAt;

    @Column(name = "last_finished_at")
    private @Nullable Instant lastFinishedAt;

    void open() {
        lastOpenedAt = Instant.now();
    }

    void finish() {
        lastFinishedAt = Instant.now();
        read = true;
        scrollPosition = SaveChapterPositionRequest.END_OF_CHAPTER;
    }

    protected ChapterProgressEntity() {
    }

    ChapterProgressEntity(Long userId, Long chapterId) {
        this.userId = userId;
        this.chapterId = chapterId;
        this.readAt = Instant.now();
    }

    @PrePersist
    @PreUpdate
    void touch() {
        this.readAt = Instant.now();
    }

    Long getChapterId() {
        return chapterId;
    }

    boolean isRead() {
        return read;
    }

    void setRead(boolean read) {
        this.read = read;
    }

    int getScrollPosition() {
        return scrollPosition;
    }

    void setScrollPosition(int scrollPosition) {
        this.scrollPosition = scrollPosition;
    }

    @Nullable Instant getLastOpenedAt() {
        return lastOpenedAt;
    }

    @Nullable Instant getLastFinishedAt() {
        return lastFinishedAt;
    }

    Instant getReadAt() {
        return readAt;
    }
}

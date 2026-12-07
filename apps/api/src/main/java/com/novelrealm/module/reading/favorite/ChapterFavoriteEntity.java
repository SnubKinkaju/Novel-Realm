package com.novelrealm.module.reading.favorite;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

/** A chapter a reader bookmarked: the pair (user, chapter) is the key. */
@Entity
@Table(name = "chapter_favorite")
@IdClass(ChapterFavoriteId.class)
class ChapterFavoriteEntity {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @Id
    @Column(name = "chapter_id")
    private Long chapterId;

    @Column(name = "favorited_at", nullable = false, updatable = false)
    private Instant favoritedAt;

    protected ChapterFavoriteEntity() {
    }

    ChapterFavoriteEntity(Long userId, Long chapterId) {
        this.userId = userId;
        this.chapterId = chapterId;
        this.favoritedAt = Instant.now();
    }

    @PrePersist
    void onAdd() {
        this.favoritedAt = Instant.now();
    }

    Long getChapterId() {
        return chapterId;
    }

    Instant getFavoritedAt() {
        return favoritedAt;
    }
}

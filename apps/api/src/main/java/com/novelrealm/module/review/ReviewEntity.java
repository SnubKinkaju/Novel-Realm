package com.novelrealm.module.review;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

/**
 * A reader's rating of a novel, with an optional text. The pair (user, novel) is unique in the table: a reader revises
 * their review rather than adding another.
 */
@Entity
@Table(name = "review")
class ReviewEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private Long userId;

    @Column(name = "novel_id", nullable = false, updatable = false)
    private Long novelId;

    @Column(nullable = false)
    private short rating;

    @Column(columnDefinition = "TEXT")
    private String body;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ReviewEntity() {
    }

    ReviewEntity(Long userId, Long novelId, short rating, String body) {
        this.userId = userId;
        this.novelId = novelId;
        this.rating = rating;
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

    void revise(short newRating, String newBody) {
        this.rating = newRating;
        this.body = newBody;
    }

    Long getId() {
        return id;
    }

    Long getUserId() {
        return userId;
    }

    Long getNovelId() {
        return novelId;
    }

    short getRating() {
        return rating;
    }

    String getBody() {
        return body;
    }

    Instant getCreatedAt() {
        return createdAt;
    }

    Instant getUpdatedAt() {
        return updatedAt;
    }
}

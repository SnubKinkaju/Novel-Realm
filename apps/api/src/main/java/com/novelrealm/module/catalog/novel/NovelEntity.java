package com.novelrealm.module.catalog.novel;

import java.time.Instant;
import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import org.jspecify.annotations.Nullable;

/** A work, as the sheet of its default edition names it. */
@Entity
@Table(name = "novels")
class NovelEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private @Nullable Long id;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private String author;

    @Column(nullable = true)
    private @Nullable String coverImageUrl;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    protected NovelEntity() {}

    /** The times are those of the creation until {@link #onCreate()} sets those of the insert. */
    NovelEntity(String title, String author, @Nullable String coverImageUrl) {
        Instant now = Instant.now();
        this.title = title;
        this.author = author;
        this.coverImageUrl = coverImageUrl;
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
        this.updatedAt = Instant.now();
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    Long getId() {
        return Objects.requireNonNull(id, "The novel is not saved yet");
    }

    String getTitle() {
        return title;
    }

    String getAuthor() {
        return author;
    }

    @Nullable String getCoverUrl() {
        return coverImageUrl;
    }

    Instant getCreatedAt() {
        return createdAt;
    }

    /**
     * Writes the fields a sheet gives, and tells whether any of them changed. A sheet without a cover keeps the one the
     * work has: the check of the sheet drops a cover off its source's hosts, which must not clear a good one.
     */
    boolean rewrite(String newTitle, String newAuthor, @Nullable String newCover) {
        String cover = newCover == null ? coverImageUrl : newCover;

        if (title.equals(newTitle) && author.equals(newAuthor) && Objects.equals(coverImageUrl, cover)) {
            return false;
        }

        this.title = newTitle;
        this.author = newAuthor;
        this.coverImageUrl = cover;

        return true;
    }
}

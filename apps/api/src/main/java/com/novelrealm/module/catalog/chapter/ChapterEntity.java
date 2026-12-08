package com.novelrealm.module.catalog.chapter;

import java.math.BigDecimal;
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
import jakarta.persistence.UniqueConstraint;

import org.jspecify.annotations.Nullable;

@Entity
@Table(name = "chapters", uniqueConstraints = @UniqueConstraint(columnNames = {"novel_id", "chapter_number"}))
class ChapterEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private @Nullable Long id;

    @Column(name = "novel_id", nullable = false)
    private Long novelId;

    @Column(nullable = false)
    private Integer chapterNumber;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private String content;

    /** The number at the source, which may have decimals; null for a chapter stored before the source. */
    @Column(name = "source_number")
    private @Nullable BigDecimal sourceNumber;

    @Column(name = "locked", nullable = false)
    private boolean locked = false;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    protected ChapterEntity() {
    }

    /** The times are those of the creation until {@link #onCreate()} sets those of the insert. */
    ChapterEntity(Long novelId, Integer chapterNumber, String title, String content) {
        Instant now = Instant.now();
        this.novelId = novelId;
        this.chapterNumber = chapterNumber;
        this.title = title;
        this.content = content;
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
        return Objects.requireNonNull(id, "The chapter is not saved yet");
    }

    Long getNovelId() {
        return novelId;
    }

    Integer getChapterNumber() {
        return chapterNumber;
    }

    String getTitle() {
        return title;
    }

    String getContent() {
        return content;
    }

    Instant getCreatedAt() {
        return createdAt;
    }

    @Nullable BigDecimal getSourceNumber() {
        return sourceNumber;
    }

    void setSourceNumber(BigDecimal sourceNumber) {
        this.sourceNumber = sourceNumber;
    }
}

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
@Table(name = "chapters", uniqueConstraints = @UniqueConstraint(columnNames = {"edition_id", "chapter_number"}))
class ChapterEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private @Nullable Long id;

    /** The work of the edition, repeated for the queries by work. */
    @Column(name = "novel_id", nullable = false)
    private Long novelId;

    @Column(name = "edition_id", nullable = false)
    private Long editionId;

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

    /**
     * The address of the chapter at its source, as the app's extension of the source names it; null for a chapter
     * stored before the editions had addresses, until a member reports it.
     */
    @Column(name = "address")
    private @Nullable String address;

    /** When the source published the chapter, null until a member reports it. */
    @Column(name = "published_at")
    private @Nullable Instant publishedAt;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    protected ChapterEntity() {
    }

    /**
     * A chapter of an edition, of the work the request names, under the given title. The times are those of the
     * creation until {@link #onCreate()} sets those of the insert.
     */
    ChapterEntity(Long editionId, ChapterImportRequest imported, String title) {
        Instant now = Instant.now();
        this.novelId = imported.novelId();
        this.editionId = editionId;
        this.chapterNumber = imported.chapterNumber();
        this.title = title;
        this.content = imported.content();
        this.sourceNumber = imported.sourceNumber();
        this.address = imported.address();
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

    Long getEditionId() {
        return editionId;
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
}

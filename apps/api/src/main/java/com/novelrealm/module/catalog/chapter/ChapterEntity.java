package com.novelrealm.module.catalog.chapter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import org.jspecify.annotations.Nullable;

/** A chapter of an edition, which the sheet reports store in one statement and this entity only reads. */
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

    /** The number at the source, which may have decimals; null for a chapter stored before the source. */
    @Column(name = "source_number")
    private @Nullable BigDecimal sourceNumber;

    /** The address of the chapter at its source, as the app's extension of the source names it. */
    @Column(nullable = false)
    private String address;

    /** When the source published the chapter, null when the report did not say. */
    @Column(name = "published_at")
    private @Nullable Instant publishedAt;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected ChapterEntity() {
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

    Instant getCreatedAt() {
        return createdAt;
    }

    @Nullable BigDecimal getSourceNumber() {
        return sourceNumber;
    }
}

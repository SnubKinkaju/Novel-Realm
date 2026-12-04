package com.novelrealm.module.catalog.chapter;

import java.math.BigDecimal;
import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "chapters", uniqueConstraints = @UniqueConstraint(columnNames = {"novel_id", "chapter_number"}))
class ChapterEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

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
    private BigDecimal sourceNumber;

    @Column(name = "locked", nullable = false)
    private boolean locked = false;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    protected ChapterEntity() {
    }

    ChapterEntity(Long novelId, Integer chapterNumber, String title, String content) {
        this.novelId = novelId;
        this.chapterNumber = chapterNumber;
        this.title = title;
        this.content = content;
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
        return id;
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

    BigDecimal getSourceNumber() {
        return sourceNumber;
    }

    void setSourceNumber(BigDecimal sourceNumber) {
        this.sourceNumber = sourceNumber;
    }
}

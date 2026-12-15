package com.novelrealm.module.catalog.novel;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import com.novelrealm.module.catalog.edition.SourceFreshnessProjection;
import com.novelrealm.module.catalog.genre.GenreEntity;

/**
 * A novel stored before the catalogue had a source has no source identity ({@code source}, {@code sourceId},
 * {@code sourceSlug}) nor freshness: every column of them is nullable. See docs/features/ingestion.md.
 */
@Entity
@Table(name = "novels")
class NovelEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private @Nullable Long id;

    @Column(unique = true)
    private String slug;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private String author;

    @Column(nullable = false)
    private String description = "";

    @Column(nullable = true)
    private @Nullable String coverImageUrl;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private NovelStatus status;

    @Column(name = "is_nsfw", nullable = false)
    private boolean nsfw = false;

    @Column(name = "source")
    private @Nullable String source;

    @Column(name = "source_id")
    private @Nullable Long sourceId;

    @Column(name = "source_slug")
    private @Nullable String sourceSlug;

    @Column(name = "source_chapter_count")
    private @Nullable Integer sourceChapterCount;

    @Column(name = "source_latest_number")
    private @Nullable BigDecimal sourceLatestNumber;

    @Column(name = "source_last_chapter_at")
    private @Nullable Instant sourceLastChapterAt;

    @Column(name = "last_synced_at")
    private @Nullable Instant lastSyncedAt;

    @ManyToMany
    @JoinTable(
            name = "novel_genre",
            joinColumns = @JoinColumn(name = "novel_id"),
            inverseJoinColumns = @JoinColumn(name = "genre_id"))
    private Set<GenreEntity> genres = new HashSet<>();

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    protected NovelEntity() {}

    /**
     * A novel with an empty description and no cover. The times are those of the creation until {@link #onCreate()}
     * sets those of the insert.
     */
    NovelEntity(String slug, String title, String author, NovelStatus status) {
        Instant now = Instant.now();
        this.slug = slug;
        this.title = title;
        this.author = author;
        this.status = status;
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

    String getSlug() {
        return slug;
    }

    String getTitle() {
        return title;
    }

    String getAuthor() {
        return author;
    }

    String getDescription() {
        return description;
    }

    @Nullable String getCoverUrl() {
        return coverImageUrl;
    }

    NovelStatus getStatus() {
        return status;
    }

    Set<GenreEntity> getGenres() {
        return genres;
    }

    Instant getCreatedAt() {
        return createdAt;
    }

    @Nullable String getSource() {
        return source;
    }

    @Nullable Long getSourceId() {
        return sourceId;
    }

    @Nullable String getSourceSlug() {
        return sourceSlug;
    }

    SourceFreshnessProjection getFreshness() {
        return new SourceFreshnessProjection(sourceChapterCount, sourceLatestNumber, sourceLastChapterAt);
    }

    @Nullable Instant getLastSyncedAt() {
        return lastSyncedAt;
    }

    void setTitle(String title) {
        this.title = title;
    }

    void setAuthor(String author) {
        this.author = author;
    }

    void setDescription(String description) {
        this.description = description;
    }

    void setCoverImageUrl(String coverImageUrl) {
        this.coverImageUrl = coverImageUrl;
    }

    void setStatus(NovelStatus status) {
        this.status = status;
    }

    void setNsfw(boolean nsfw) {
        this.nsfw = nsfw;
    }

    void setGenres(Set<GenreEntity> genres) {
        this.genres = genres;
    }

    void setSourceSlug(String sourceSlug) {
        this.sourceSlug = sourceSlug;
    }

    void attachSource(String source, long sourceId, String sourceSlug) {
        this.source = source;
        this.sourceId = sourceId;
        this.sourceSlug = sourceSlug;
    }

    void setFreshness(SourceFreshnessProjection freshness) {
        this.sourceChapterCount = freshness.chapterCount();
        this.sourceLatestNumber = freshness.latestNumber();
        this.sourceLastChapterAt = freshness.lastChapterAt();
    }

    void setLastSyncedAt(Instant lastSyncedAt) {
        this.lastSyncedAt = lastSyncedAt;
    }

    /** Adds the genres of a work merged into this one to its own. */
    void takeGenresOf(NovelEntity absorbed) {
        genres.addAll(absorbed.genres);
    }

    /** Takes the source identity and the freshness of a work merged into this one, which came from no source. */
    void takeSourceOf(NovelEntity absorbed) {
        this.source = absorbed.source;
        this.sourceId = absorbed.sourceId;
        this.sourceSlug = absorbed.sourceSlug;
        this.lastSyncedAt = absorbed.lastSyncedAt;
        setFreshness(absorbed.getFreshness());
    }
}

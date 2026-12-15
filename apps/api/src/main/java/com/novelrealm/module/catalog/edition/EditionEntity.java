package com.novelrealm.module.catalog.edition;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

/**
 * A novel as one source publishes it: the pair of its source and its address there is its identity. The member who
 * first reported it, {@code reportedBy}, and {@code lastReportedAt}, when a report last wrote the fields of its sheet,
 * are null for an edition the ingestion stored until a member reports it. {@code mergedAt} is null for an edition
 * stored with its work, and the time of the merge that moved it there else. {@code pendingSheetChange} is a change of
 * the fields one member reported, {@code pendingSheetBy}, which waits for a second member; {@code reportedCheckAt} and
 * {@code reportedCheckBy} are the last check a member reported, which {@code lastCheckedAt} follows once another
 * member checked it too.
 */
@Entity
@Table(name = "novel_editions")
class EditionEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private @Nullable Long id;

    @Column(name = "novel_id", nullable = false)
    private Long novelId;

    @Column(nullable = false)
    private String source;

    @Column(nullable = false)
    private String address;

    @Column(nullable = false)
    private String language;

    @Column(name = "chapter_count")
    private @Nullable Integer chapterCount;

    @Column(name = "latest_number")
    private @Nullable BigDecimal latestNumber;

    @Column(name = "last_chapter_at")
    private @Nullable Instant lastChapterAt;

    @Column(name = "last_checked_at")
    private @Nullable Instant lastCheckedAt;

    @Column(name = "reported_by")
    private @Nullable Long reportedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "last_reported_at")
    private @Nullable Instant lastReportedAt;

    @Column(name = "merged_at")
    private @Nullable Instant mergedAt;

    @Column(name = "pending_sheet_change")
    private @Nullable String pendingSheetChange;

    @Column(name = "pending_sheet_by")
    private @Nullable Long pendingSheetBy;

    @Column(name = "reported_check_at")
    private @Nullable Instant reportedCheckAt;

    @Column(name = "reported_check_by")
    private @Nullable Long reportedCheckBy;

    protected EditionEntity() {
    }

    /** The time is that of the creation until {@link #onCreate()} sets that of the insert. */
    EditionEntity(Long novelId, String source, String address, String language) {
        this.novelId = novelId;
        this.source = source;
        this.address = address;
        this.language = language;
        this.createdAt = Instant.now();
    }

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
    }

    Long getId() {
        return Objects.requireNonNull(id, "The edition is not saved yet");
    }

    Long getNovelId() {
        return novelId;
    }

    String getSource() {
        return source;
    }

    String getAddress() {
        return address;
    }

    String getLanguage() {
        return language;
    }

    SourceFreshnessProjection getFreshness() {
        return new SourceFreshnessProjection(chapterCount, latestNumber, lastChapterAt);
    }

    @Nullable Instant getLastCheckedAt() {
        return lastCheckedAt;
    }

    @Nullable Instant getLastReportedAt() {
        return lastReportedAt;
    }

    /** The edition now stands at this address of this source, as when a source takes over a legacy novel. */
    void relocate(String source, String address, String language) {
        this.source = source;
        this.address = address;
        this.language = language;
    }

    void setFreshness(SourceFreshnessProjection freshness) {
        this.chapterCount = freshness.chapterCount();
        this.latestNumber = freshness.latestNumber();
        this.lastChapterAt = freshness.lastChapterAt();
    }

    void setLastCheckedAt(Instant lastCheckedAt) {
        this.lastCheckedAt = lastCheckedAt;
    }

    /** A member reported the sheet of the edition now, its fields included. */
    void reportedBy(Long memberId, Instant at) {
        this.reportedBy = memberId;
        this.lastReportedAt = at;
    }

    boolean isReportedBy(Long memberId) {
        return memberId.equals(reportedBy);
    }

    /** Whether another member than this one reported this very change of the fields of its sheet. */
    boolean isProposedByAnother(String change, Long memberId) {
        return change.equals(pendingSheetChange) && pendingSheetBy != null && !pendingSheetBy.equals(memberId);
    }

    void propose(String change, Long memberId) {
        this.pendingSheetChange = change;
        this.pendingSheetBy = memberId;
    }

    /** A report wrote the fields of its sheet now: the change waiting for a second member goes. */
    void sheetRewritten(Instant at) {
        this.lastReportedAt = at;
        this.pendingSheetChange = null;
        this.pendingSheetBy = null;
    }

    @Nullable Instant getReportedCheckAt() {
        return reportedCheckAt;
    }

    @Nullable Long getReportedCheckBy() {
        return reportedCheckBy;
    }

    void reportedCheck(Long memberId, Instant at) {
        this.reportedCheckBy = memberId;
        this.reportedCheckAt = at;
    }
}

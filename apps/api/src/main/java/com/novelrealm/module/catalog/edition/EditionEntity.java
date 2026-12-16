package com.novelrealm.module.catalog.edition;

import java.time.Duration;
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
 * A novel as one source publishes it: the pair of the family key of its source and its address there is its identity.
 * The member who first reported it, {@code reportedBy}, alone writes the fields of its work, and {@code lastReportedAt}
 * is when a report last did; both are null for an edition stored before the reports. {@code mergedAt} is null for an
 * edition stored with its work, and the time of the merge that moved it there else.
 */
@Entity
@Table(name = "novel_editions")
class EditionEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private @Nullable Long id;

    @Column(name = "novel_id", nullable = false)
    private Long novelId;

    @Column(nullable = false, updatable = false)
    private String source;

    @Column(nullable = false, updatable = false)
    private String address;

    @Column(nullable = false, updatable = false)
    private String language;

    @Column(name = "reported_by", updatable = false)
    private @Nullable Long reportedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "last_reported_at")
    private @Nullable Instant lastReportedAt;

    @Column(name = "merged_at")
    private @Nullable Instant mergedAt;

    protected EditionEntity() {
    }

    /** The edition a member reported first, now. */
    EditionEntity(Long novelId, String source, String address, String language, Long reportedBy) {
        Instant now = Instant.now();
        this.novelId = novelId;
        this.source = source;
        this.address = address;
        this.language = language;
        this.reportedBy = reportedBy;
        this.createdAt = now;
        this.lastReportedAt = now;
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

    /**
     * Whether a report of this member may write the fields of the work now, and records that it does: the member who
     * created the edition may, once the last write is {@code interval} old.
     */
    boolean takeFieldsWrite(Long memberId, Instant now, Duration interval) {
        boolean due = lastReportedAt == null || !lastReportedAt.plus(interval).isAfter(now);

        if (!due || !memberId.equals(reportedBy)) {
            return false;
        }

        this.lastReportedAt = now;

        return true;
    }
}

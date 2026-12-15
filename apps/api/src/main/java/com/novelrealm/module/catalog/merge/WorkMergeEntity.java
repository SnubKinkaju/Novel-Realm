package com.novelrealm.module.catalog.merge;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

/**
 * One merge of two works: the absorbed id is logged once, since its work is gone after it. The time keeps the precision
 * of its column, so that the merge reads the same when it is answered again.
 */
@Entity
@Table(name = "work_merge")
class WorkMergeEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private @Nullable Long id;

    @Column(name = "kept_novel_id", nullable = false, updatable = false)
    private Long keptNovelId;

    @Column(name = "absorbed_novel_id", nullable = false, updatable = false)
    private Long absorbedNovelId;

    @Column(name = "absorbed_title", nullable = false, updatable = false)
    private String absorbedTitle;

    @Column(name = "merged_by")
    private @Nullable Long mergedBy;

    @Column(name = "merged_at", nullable = false, updatable = false)
    private Instant mergedAt;

    protected WorkMergeEntity() {
    }

    WorkMergeEntity(Long keptNovelId, Long absorbedNovelId, String absorbedTitle, Long mergedBy) {
        this.keptNovelId = keptNovelId;
        this.absorbedNovelId = absorbedNovelId;
        this.absorbedTitle = absorbedTitle;
        this.mergedBy = mergedBy;
        this.mergedAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    Long getKeptNovelId() {
        return keptNovelId;
    }

    Long getAbsorbedNovelId() {
        return absorbedNovelId;
    }

    String getAbsorbedTitle() {
        return absorbedTitle;
    }

    @Nullable Long getMergedBy() {
        return mergedBy;
    }

    Instant getMergedAt() {
        return mergedAt;
    }
}

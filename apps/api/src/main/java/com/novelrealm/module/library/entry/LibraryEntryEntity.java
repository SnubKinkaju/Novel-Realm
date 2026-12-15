package com.novelrealm.module.library.entry;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

/**
 * A novel a reader follows, with their reading status and the edition they read it in: the pair (user, novel) is the
 * key.
 */
@Entity
@Table(name = "library_entry")
@IdClass(LibraryEntryId.class)
class LibraryEntryEntity {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @Id
    @Column(name = "novel_id")
    private Long novelId;

    @Column(name = "edition_id", nullable = false)
    private Long editionId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ReadingStatus status;

    @Column(name = "added_at", nullable = false, updatable = false)
    private Instant addedAt;

    protected LibraryEntryEntity() {
    }

    /** The time is that of the creation until {@link #onAdd()} sets that of the insert. */
    LibraryEntryEntity(Long userId, Long novelId, Long editionId, ReadingStatus status) {
        this.userId = userId;
        this.novelId = novelId;
        this.editionId = editionId;
        this.status = status;
        this.addedAt = Instant.now();
    }

    @PrePersist
    void onAdd() {
        this.addedAt = Instant.now();
    }

    Long getUserId() {
        return userId;
    }

    Long getNovelId() {
        return novelId;
    }

    Long getEditionId() {
        return editionId;
    }

    ReadingStatus getStatus() {
        return status;
    }

    void setStatus(ReadingStatus status) {
        this.status = status;
    }

    Instant getAddedAt() {
        return addedAt;
    }
}

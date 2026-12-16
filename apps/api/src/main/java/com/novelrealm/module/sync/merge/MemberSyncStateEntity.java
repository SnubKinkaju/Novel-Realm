package com.novelrealm.module.sync.merge;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * The sync state of a member: the last seq their rows hold, whose row lock serialises their syncs. The repositories of
 * the sync read and write their tables a batch at a time with native queries, and name this entity as their domain
 * type; no code loads or saves it.
 */
@Entity
@Table(name = "member_sync_state")
public class MemberSyncStateEntity {
    @Id
    @Column(name = "user_id")
    private Long userId;

    @Column(name = "last_seq", nullable = false)
    private long lastSeq;

    protected MemberSyncStateEntity() {
    }
}

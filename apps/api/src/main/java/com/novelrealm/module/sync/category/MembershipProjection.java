package com.novelrealm.module.sync.category;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import com.novelrealm.module.sync.exchange.SyncRequest.SyncMembership;

/**
 * Whether a member's novel is filed under one of their categories, its removal included.
 *
 * @param novelRowId the row of the novel among the member's novels
 * @param changedBy  the device whose change won last, null when none is known
 */
public record MembershipProjection(
        long novelRowId, long categoryId, UUID categoryUuid, boolean member, long at, @Nullable UUID changedBy,
        long seq) {

    public SyncMembership toPull() {
        return new SyncMembership(categoryUuid, member, at);
    }
}

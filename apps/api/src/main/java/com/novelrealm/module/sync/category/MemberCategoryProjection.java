package com.novelrealm.module.sync.category;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import com.novelrealm.module.sync.exchange.SyncResponse.SyncCategoryPull;
import com.novelrealm.module.sync.exchange.SyncRequest.SyncNumber;
import com.novelrealm.module.sync.exchange.SyncRequest.SyncText;
import com.novelrealm.module.sync.merge.SyncMergeService.Authors;

/**
 * A category of a member as the server holds it. A group the member never set is null.
 *
 * @param id         its id on the server, 0 before it is stored
 * @param deletedAt  when the member deleted it, in epoch milliseconds, null while it is alive
 * @param mergedInto the category of the same name it was merged into, null when it was not
 * @param authors    the device whose change of each field won last
 */
public record MemberCategoryProjection(
        long id, UUID uuid, @Nullable SyncText name, @Nullable SyncNumber order, @Nullable SyncNumber flags,
        @Nullable Long deletedAt, @Nullable UUID mergedInto, Authors authors, long seq) {

    /** A category no row holds yet: a membership names it before the category itself arrives. */
    static MemberCategoryProjection placeholder(UUID uuid) {
        return new MemberCategoryProjection(0, uuid, null, null, null, null, null, Authors.NONE, 0);
    }

    public boolean deleted() {
        return deletedAt != null;
    }

    public SyncCategoryPull toPull() {
        return new SyncCategoryPull(uuid, name, order, flags, deletedAt, id);
    }

    MemberCategoryProjection changed(long newSeq) {
        return new MemberCategoryProjection(id, uuid, name, order, flags, deletedAt, mergedInto, authors, newSeq);
    }

    MemberCategoryProjection absorbedInto(MemberCategoryProjection kept, long now, long newSeq) {
        return new MemberCategoryProjection(id, uuid, name, order, flags, now, kept.uuid(), authors, newSeq);
    }

    MemberCategoryProjection storedAs(long storedId) {
        return new MemberCategoryProjection(storedId, uuid, name, order, flags, deletedAt, mergedInto, authors, seq);
    }
}

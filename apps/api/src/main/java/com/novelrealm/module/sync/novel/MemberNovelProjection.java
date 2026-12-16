package com.novelrealm.module.sync.novel;

import java.util.Objects;

import org.jspecify.annotations.Nullable;

import com.novelrealm.module.sync.exchange.SyncNovelId;
import com.novelrealm.module.sync.exchange.SyncRequest.SyncCover;
import com.novelrealm.module.sync.exchange.SyncRequest.SyncFavorite;
import com.novelrealm.module.sync.exchange.SyncRequest.SyncMove;
import com.novelrealm.module.sync.exchange.SyncRequest.SyncNumber;
import com.novelrealm.module.sync.exchange.SyncRequest.SyncSnapshot;
import com.novelrealm.module.sync.exchange.SyncRequest.SyncText;
import com.novelrealm.module.sync.exchange.SyncResponse.SyncNovelLink;
import com.novelrealm.module.sync.merge.SyncMergeService.Authors;

/**
 * A novel of a member as the server holds it. A group the member never set is null.
 *
 * @param id        its row among the member's novels, 0 before it is stored
 * @param editionId the edition of the catalogue at its address, null while the catalogue lacks it
 * @param workId    the work that holds that edition today
 * @param authors   the device whose change of each group won last
 */
public record MemberNovelProjection(
        long id, SyncNovelId key, SyncSnapshot snapshot, @Nullable SyncFavorite favorite, @Nullable SyncText notes,
        @Nullable SyncNumber chapterFlags, @Nullable SyncMove movedTo, @Nullable SyncCover customCover,
        @Nullable Long editionId, @Nullable Long workId, Authors authors, long seq) {

    /** A novel no row holds yet, as its first push describes it. */
    static MemberNovelProjection fresh(SyncNovelId key, SyncSnapshot snapshot) {
        return new MemberNovelProjection(0, key, snapshot, null, null, null, null, null, null, null, Authors.NONE, 0);
    }

    public boolean stored() {
        return id != 0;
    }

    /** The ids of the catalogue a device asks the community with, once the catalogue holds the novel. */
    public @Nullable SyncNovelLink link() {
        return editionId == null || workId == null ? null : new SyncNovelLink(workId, editionId);
    }

    /** Whether another projection holds the same values the member set, whatever its snapshot. */
    boolean sameGroupsAs(MemberNovelProjection other) {
        return Objects.equals(favorite, other.favorite) && Objects.equals(notes, other.notes)
                && Objects.equals(chapterFlags, other.chapterFlags) && Objects.equals(movedTo, other.movedTo)
                && Objects.equals(customCover, other.customCover);
    }

    MemberNovelProjection changed(long newSeq) {
        return new MemberNovelProjection(id, key, snapshot, favorite, notes, chapterFlags, movedTo, customCover,
                editionId, workId, authors, newSeq);
    }

    MemberNovelProjection storedAs(long storedId) {
        return new MemberNovelProjection(storedId, key, snapshot, favorite, notes, chapterFlags, movedTo, customCover,
                editionId, workId, authors, seq);
    }
}

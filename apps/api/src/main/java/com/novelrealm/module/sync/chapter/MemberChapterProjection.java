package com.novelrealm.module.sync.chapter;

import java.util.Objects;

import org.jspecify.annotations.Nullable;

import com.novelrealm.module.sync.exchange.SyncRequest.SyncFinished;
import com.novelrealm.module.sync.exchange.SyncRequest.SyncFlag;
import com.novelrealm.module.sync.exchange.SyncRequest.SyncPosition;
import com.novelrealm.module.sync.exchange.SyncRequest.SyncReading;
import com.novelrealm.module.sync.exchange.SyncResponse.SyncChapterLink;
import com.novelrealm.module.sync.exchange.SyncResponse.SyncChapterPull;
import com.novelrealm.module.sync.merge.SyncMergeService.Authors;

/**
 * A chapter of a member's novel as the server holds it. A group the member never set is null.
 *
 * @param id            its row among the member's chapters, 0 before it is stored
 * @param novelRowId    the row of its novel
 * @param durationTotal the reading time of every device together, in milliseconds
 * @param chapterId     the chapter of the catalogue at its address, null while the catalogue lacks it
 * @param ordinal       that chapter's place in its edition
 * @param authors       the device whose change of each group won last
 */
public record MemberChapterProjection(
        long id, long novelRowId, String url, String name, double number, @Nullable SyncFlag read,
        @Nullable SyncFlag bookmark, @Nullable SyncFinished finished, @Nullable SyncPosition position,
        @Nullable SyncReading history, long durationTotal, @Nullable Long chapterId, @Nullable Integer ordinal,
        Authors authors, long seq) {

    static MemberChapterProjection fresh(long novelRowId, String url, String name, double number) {
        return new MemberChapterProjection(0, novelRowId, url, name, number, null, null, null, null, null, 0, null,
                null, Authors.NONE, 0);
    }

    public boolean stored() {
        return id != 0;
    }

    public SyncChapterPull toPull() {
        SyncChapterLink link = chapterId == null || ordinal == null ? null : new SyncChapterLink(chapterId, ordinal);

        return new SyncChapterPull(url, name, number, read, bookmark, finished, position, history, durationTotal,
                link);
    }

    /** Whether another projection holds the same values the member set, whatever their reading times. */
    boolean sameMarksAs(MemberChapterProjection other) {
        return Objects.equals(read, other.read) && Objects.equals(bookmark, other.bookmark)
                && Objects.equals(finished, other.finished) && Objects.equals(position, other.position)
                && Objects.equals(history, other.history);
    }

    MemberChapterProjection changed(long newSeq) {
        return new MemberChapterProjection(id, novelRowId, url, name, number, read, bookmark, finished, position,
                history, durationTotal, chapterId, ordinal, authors, newSeq);
    }
}

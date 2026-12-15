package com.novelrealm.module.library.migration;

import java.util.List;

/**
 * A member moved a library entry to another edition. It is published in the transaction of the move: the reading
 * module carries what the member read of each chapter of the map to its counterpart there.
 *
 * @param fromNovelId  the work the entry followed
 * @param toNovelId    the work of the edition it follows now, the same one for an edition of the same work
 * @param chapters     each chapter of the old edition and its counterpart in the new one
 * @param readChapters whether what the member read of a chapter goes to its counterpart, Mihon's "Chapters"
 * @param keepsOld     whether the old entry stays in the library, Mihon's copy: what the member read stays there too
 */
public record LibraryEditionMovedEvent(
        Long memberId,
        Long fromNovelId,
        Long toNovelId,
        List<ChapterPair> chapters,
        boolean readChapters,
        boolean keepsOld) {

    /** A chapter of the old edition and the chapter of the new one that stands for it. */
    public record ChapterPair(Long fromChapterId, Long toChapterId) {}
}

package com.novelrealm.module.library.migration;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * The move of a library entry to another edition, with Mihon's options.
 *
 * @param toEditionId  the edition the entry follows from now on, of the same work or of another
 * @param chapterMap   each chapter of the entry's edition the member read or bookmarked, and its counterpart in the
 *                     new edition: the app pairs them by their numbers, each chapter at most once on either side
 * @param readChapters Mihon's "Chapters": what the member read of a chapter, and its bookmark, go to its counterpart
 * @param categories   Mihon's "Categories": the work of the new edition joins the shelves of the old one
 * @param keepOldEntry Mihon's copy: the old entry stays in the library with what was read in it; within one work the
 *                     entry only changes edition
 */
record LibraryEditionMoveRequest(
        @NotNull @Positive Long toEditionId,
        @NotNull @Size(max = LibraryEditionMoveRequest.MAX_CHAPTERS) List<@NotNull @Valid ChapterPairRequest> chapterMap,
        boolean readChapters,
        boolean categories,
        boolean keepOldEntry) {

    static final int MAX_CHAPTERS = 5_000;

    /** A chapter of the entry's edition and its counterpart in the new edition. */
    record ChapterPairRequest(@NotNull @Positive Long fromChapterId, @NotNull @Positive Long toChapterId) {}
}

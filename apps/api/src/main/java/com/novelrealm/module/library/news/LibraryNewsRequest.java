package com.novelrealm.module.library.news;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/** The editions of a library the app updates, each with the last chapter the app holds of it. */
record LibraryNewsRequest(
        @NotNull @Size(max = LibraryNewsRequest.MAX_EDITIONS) List<@NotNull @Valid HeldEditionRequest> editions) {

    static final int MAX_EDITIONS = 500;

    /**
     * An edition of the library as the app holds it.
     *
     * @param editionId           the edition the member follows a novel through
     * @param latestChapterNumber the highest {@code chapterNumber} among the chapters of the edition the app holds, as
     *                            the server numbers them; null when it holds none
     */
    record HeldEditionRequest(@NotNull Long editionId, @Nullable Integer latestChapterNumber) {

        /** The number every later chapter is news after: below every number when the app holds no chapter. */
        int heldUpTo() {
            return latestChapterNumber == null ? Integer.MIN_VALUE : latestChapterNumber;
        }
    }
}

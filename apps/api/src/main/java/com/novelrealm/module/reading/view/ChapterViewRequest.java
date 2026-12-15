package com.novelrealm.module.reading.view;

import org.jspecify.annotations.Nullable;

public record ChapterViewRequest(@Nullable ChapterReadFilter readFilter, @Nullable Boolean bookmarkedOnly,
        @Nullable ChapterSort sortBy, @Nullable ChapterDirection sortDirection, @Nullable ChapterDisplay displayMode) {

    public enum ChapterReadFilter { ALL, UNREAD, IN_PROGRESS, READ }

    public enum ChapterSort { NUMBER, TITLE, ADDED_AT }

    public enum ChapterDirection { ASC, DESC }

    public enum ChapterDisplay { TITLE_AND_NUMBER, NUMBER_ONLY }

    static final ChapterViewRequest EMPTY = new ChapterViewRequest(null, null, null, null, null);
    // The newest chapters first, as Mihon's default sort of the chapters and as the page of a novel on its site.
    static final ChapterViewRequest DEFAULT = new ChapterViewRequest(ChapterReadFilter.ALL, false,
            ChapterSort.NUMBER, ChapterDirection.DESC, ChapterDisplay.TITLE_AND_NUMBER);

    ChapterViewRequest inherit(ChapterViewRequest base) {
        return new ChapterViewRequest(readFilter == null ? base.readFilter : readFilter,
                bookmarkedOnly == null ? base.bookmarkedOnly : bookmarkedOnly, sortBy == null ? base.sortBy : sortBy,
                sortDirection == null ? base.sortDirection : sortDirection,
                displayMode == null ? base.displayMode : displayMode);
    }
}

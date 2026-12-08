package com.novelrealm.module.library.browse;

import org.jspecify.annotations.Nullable;

import com.novelrealm.module.library.entry.ReadingStatus;

public record LibraryBrowseRequest(ShelfScopeType scope, @Nullable Long categoryId, String q,
                                   @Nullable ReadingStatus status, boolean unreadOnly, LibraryBrowseSort sort,
                                   int page, int size, @Nullable LibrarySortDirection direction, int seed) {
    public enum ShelfScopeType { ALL, UNCATEGORIZED, CATEGORY }
    public enum LibraryBrowseSort {
        ADDED, TITLE, UNREAD, TOTAL_CHAPTERS, LAST_READ, LAST_UPDATE, LATEST_CHAPTER, CHAPTER_FETCH_DATE, RANDOM
    }

    public enum LibrarySortDirection { ASCENDING, DESCENDING }

    /** Clients that send no direction keep the order each sort had before it could be chosen. */
    LibrarySortDirection effectiveDirection() {
        if (direction != null) {
            return direction;
        }

        return sort == LibraryBrowseSort.ADDED || sort == LibraryBrowseSort.UNREAD
                ? LibrarySortDirection.DESCENDING : LibrarySortDirection.ASCENDING;
    }
}

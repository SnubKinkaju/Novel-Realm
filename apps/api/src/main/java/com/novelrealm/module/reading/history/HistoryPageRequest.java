package com.novelrealm.module.reading.history;

import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * A page of the reading history, from the query parameters: {@code novelId} keeps one novel when present, {@code sort}
 * names a {@link HistorySort}, {@code latest} keeps only the latest reading of each novel, as Mihon's history shows it;
 * a missing parameter takes its default.
 */
record HistoryPageRequest(
        @Nullable Long novelId, @Nullable String sort, Integer page, Integer size, @Nullable Boolean latest) {

    private static final int DEFAULT_PAGE_SIZE = 20;

    HistoryPageRequest {
        page = Objects.requireNonNullElse(page, 0);
        size = Objects.requireNonNullElse(size, DEFAULT_PAGE_SIZE);
    }

    HistorySort order() {
        return HistorySort.fromParameter(sort);
    }

    boolean latestOnly() {
        return Boolean.TRUE.equals(latest);
    }
}

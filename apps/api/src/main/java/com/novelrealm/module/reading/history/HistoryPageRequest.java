package com.novelrealm.module.reading.history;

import java.util.Objects;

/**
 * A page of the reading history, from the query parameters: {@code novelId} keeps one novel when present, {@code sort}
 * names a {@link HistorySort}; a missing parameter takes its default.
 */
record HistoryPageRequest(Long novelId, String sort, Integer page, Integer size) {

    private static final int DEFAULT_PAGE_SIZE = 20;

    HistoryPageRequest {
        page = Objects.requireNonNullElse(page, 0);
        size = Objects.requireNonNullElse(size, DEFAULT_PAGE_SIZE);
    }

    HistorySort order() {
        return HistorySort.fromParameter(sort);
    }
}

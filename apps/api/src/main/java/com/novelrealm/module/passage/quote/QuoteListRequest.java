package com.novelrealm.module.passage.quote;

import java.util.Objects;

import org.jspecify.annotations.Nullable;
import org.springframework.web.bind.annotation.BindParam;

/**
 * A page of the reader's quotes, from the query parameters; the filters combine. {@code novelId} keeps one novel,
 * {@code q} searches the quoted text, {@code sort} is {@code recent} or {@code oldest}, {@code days} keeps the last
 * days only and 0 keeps every day. A missing parameter takes its default.
 */
record QuoteListRequest(
        @Nullable Long novelId,
        @BindParam("q") @Nullable String search,
        @Nullable String sort,
        Integer days,
        Integer page,
        Integer size) {

    static final String OLDEST_FIRST = "oldest";
    static final int DEFAULT_PAGE_SIZE = 20;

    QuoteListRequest {
        days = Objects.requireNonNullElse(days, 0);
        page = Objects.requireNonNullElse(page, 0);
        size = Objects.requireNonNullElse(size, DEFAULT_PAGE_SIZE);
    }

    boolean oldestFirst() {
        return OLDEST_FIRST.equalsIgnoreCase(sort);
    }
}

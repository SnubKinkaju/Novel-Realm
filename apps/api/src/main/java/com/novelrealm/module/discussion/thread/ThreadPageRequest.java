package com.novelrealm.module.discussion.thread;

import java.util.Objects;

import org.jspecify.annotations.Nullable;

/** A page of the threads of a chapter, from the query parameters; a missing parameter takes its default. */
record ThreadPageRequest(@Nullable String sort, Integer page, Integer size) {

    private static final int DEFAULT_PAGE_SIZE = 10;

    ThreadPageRequest {
        page = Objects.requireNonNullElse(page, 0);
        size = Objects.requireNonNullElse(size, DEFAULT_PAGE_SIZE);
    }

    ThreadSort order() {
        return ThreadSort.fromParameter(sort);
    }
}

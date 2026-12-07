package com.novelrealm.module.catalog.browsing;

import java.util.Arrays;
import java.util.Locale;

import org.jspecify.annotations.Nullable;

import com.novelrealm.module.catalog.novel.NovelCatalogService.SearchOrder;

/** The orders of the catalogue search. */
enum NovelSort {
    RECENT,
    TITLE,
    POPULARITY,
    RATING;

    /** The direction of a catalogue order; a search that names none takes the natural one of its order. */
    enum NovelSortDirection {
        ASC,
        DESC
    }

    /** The order a request names, ignoring case: none, or one this list does not hold, is {@link #RECENT}. */
    static NovelSort parse(@Nullable String value) {
        if (value == null) {
            return RECENT;
        }

        String requested = value.toLowerCase(Locale.ROOT);

        return Arrays.stream(values())
                .filter(sort -> sort.name().toLowerCase(Locale.ROOT).equals(requested))
                .findFirst()
                .orElse(RECENT);
    }

    /** This order in the direction asked, or in its natural one: A to Z for the title, the most first otherwise. */
    SearchOrder order(@Nullable NovelSortDirection direction) {
        boolean descending = direction == null ? this != TITLE : direction == NovelSortDirection.DESC;

        return new SearchOrder(name().toLowerCase(Locale.ROOT), descending);
    }
}

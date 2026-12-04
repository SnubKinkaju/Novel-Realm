package com.novelrealm.module.catalog.browsing;

import java.util.Arrays;
import java.util.Locale;

/** The orders of the catalogue search. */
enum NovelSort {
    RECENT,
    TITLE,
    POPULARITY,
    RATING;

    /** The order a request names, ignoring case: none, or one this list does not hold, is {@link #RECENT}. */
    static NovelSort parse(String value) {
        if (value == null) {
            return RECENT;
        }

        String requested = value.toLowerCase(Locale.ROOT);

        return Arrays.stream(values())
                .filter(sort -> sort.name().toLowerCase(Locale.ROOT).equals(requested))
                .findFirst()
                .orElse(RECENT);
    }
}

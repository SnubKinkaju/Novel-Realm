package com.novelrealm.module.reading.history;

import java.util.Locale;

import org.jspecify.annotations.Nullable;

/** The orders of the reading history. */
enum HistorySort {
    /** The latest reading first. */
    DATE,
    /** By novel title, then by chapter number: each novel reads in order. */
    NOVEL;

    /** The order a request names, case ignored; a missing or unknown name means {@link #DATE}. */
    static HistorySort fromParameter(@Nullable String parameter) {
        if (parameter == null) {
            return DATE;
        }

        return NOVEL.name().equals(parameter.toUpperCase(Locale.ROOT)) ? NOVEL : DATE;
    }
}

package com.novelrealm.module.reading.progress;

import java.util.List;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** The chapters to mark, at most {@value #MAX_CHAPTERS}: the clients send every read chapter of a novel at once. */
record BatchMarkChaptersReadRequest(
        @NotNull(message = "{FIELD_REQUIRED}")
        @Size(min = 1, max = BatchMarkChaptersReadRequest.MAX_CHAPTERS,
                message = "{SIZE_OUT_OF_RANGE}")
        List<Long> chapterIds,

        @NotNull(message = "{FIELD_REQUIRED}")
        Boolean read
) {

    static final int MAX_CHAPTERS = 10_000;
}

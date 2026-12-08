package com.novelrealm.module.reading.progress;

import java.util.List;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** The chapters to mark, at most {@value #MAX_CHAPTERS}: the clients send every read chapter of a novel at once. */
record BatchMarkChaptersReadRequest(
        @NotNull(message = "La liste des chapitres est obligatoire")
        @Size(min = 1, max = BatchMarkChaptersReadRequest.MAX_CHAPTERS,
                message = "La liste doit tenir entre 1 et 10000 chapitres")
        List<Long> chapterIds,

        @NotNull(message = "Le statut de lecture (read) est obligatoire")
        Boolean read
) {

    static final int MAX_CHAPTERS = 10_000;
}

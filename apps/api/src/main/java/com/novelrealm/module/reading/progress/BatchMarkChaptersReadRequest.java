package com.novelrealm.module.reading.progress;

import java.util.List;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

record BatchMarkChaptersReadRequest(
        @NotEmpty(message = "La liste des chapitres est obligatoire")
        List<Long> chapterIds,

        @NotNull(message = "Le statut de lecture (read) est obligatoire")
        Boolean read
) {}

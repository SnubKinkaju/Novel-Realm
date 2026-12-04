package com.novelrealm.module.reading.progress;

import jakarta.validation.constraints.NotNull;

record MarkChapterReadRequest(
        @NotNull(message = "Le statut de lecture (read) est obligatoire")
        Boolean read
) {}

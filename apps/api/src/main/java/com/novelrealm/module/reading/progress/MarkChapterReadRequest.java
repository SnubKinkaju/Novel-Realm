package com.novelrealm.module.reading.progress;

import jakarta.validation.constraints.NotNull;

record MarkChapterReadRequest(
        @NotNull(message = "{FIELD_REQUIRED}")
        Boolean read
) {}

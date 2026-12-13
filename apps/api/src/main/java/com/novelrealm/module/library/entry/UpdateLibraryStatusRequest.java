package com.novelrealm.module.library.entry;

import jakarta.validation.constraints.NotNull;

public record UpdateLibraryStatusRequest(
        @NotNull(message = "{STATUS_REQUIRED}")
        ReadingStatus status
) {}

package com.novelrealm.module.library.category;

import jakarta.validation.constraints.NotNull;

public record AddNovelToCategoryRequest(
        @NotNull(message = "{FIELD_REQUIRED}")
        Long novelId
) {}

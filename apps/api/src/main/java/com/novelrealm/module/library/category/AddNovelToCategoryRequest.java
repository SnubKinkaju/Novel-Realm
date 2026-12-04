package com.novelrealm.module.library.category;

import jakarta.validation.constraints.NotNull;

public record AddNovelToCategoryRequest(
        @NotNull(message = "L'id du roman est obligatoire")
        Long novelId
) {}

package com.novelrealm.module.library.category;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CategoryNameRequest(
        @NotBlank(message = "{SHELF_NAME_REQUIRED}")
        @Size(max = CategoryNameRequest.MAX_NAME_LENGTH,
                message = "{SHELF_NAME_TOO_LONG}")
        String name
) {
    static final int MAX_NAME_LENGTH = 100;
}

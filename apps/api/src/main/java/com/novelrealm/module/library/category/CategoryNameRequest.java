package com.novelrealm.module.library.category;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CategoryNameRequest(
        @NotBlank(message = "Le nom de l'étagère est obligatoire")
        @Size(max = CategoryNameRequest.MAX_NAME_LENGTH,
                message = "Le nom ne doit pas dépasser " + CategoryNameRequest.MAX_NAME_LENGTH + " caractères")
        String name
) {
    static final int MAX_NAME_LENGTH = 100;
}

package com.novelrealm.module.passage.activity;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** Toggles an emoji on a block: touching an emoji the reader already put removes it, another one adds it. */
record ReactToPassageRequest(
        @NotNull(message = "Le bloc est obligatoire")
        @Min(value = 0, message = "Index de bloc invalide")
        Integer blockIndex,

        @NotBlank(message = "L'emoji est obligatoire")
        String emoji
) {}

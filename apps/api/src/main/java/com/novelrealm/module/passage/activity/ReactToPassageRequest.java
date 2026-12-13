package com.novelrealm.module.passage.activity;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** Toggles an emoji on a block: touching an emoji the reader already put removes it, another one adds it. */
record ReactToPassageRequest(
        @NotNull(message = "{BLOCK_REQUIRED}")
        @Min(value = 0, message = "{BLOCK_INDEX_INVALID}")
        Integer blockIndex,

        @NotBlank(message = "{EMOJI_REQUIRED}")
        String emoji
) {}

package com.novelrealm.module.discussion.reaction;

import jakarta.validation.constraints.NotBlank;

/** Puts or removes an emoji on a message: an emoji the reader already put is removed, a new one is added. */
public record ReactToCommentRequest(
        @NotBlank(message = "L'emoji est obligatoire")
        String emoji
) {}

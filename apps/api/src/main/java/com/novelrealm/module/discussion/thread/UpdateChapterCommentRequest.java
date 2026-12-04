package com.novelrealm.module.discussion.thread;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** A new text for one's own message; nothing else of it changes. */
record UpdateChapterCommentRequest(
        @NotBlank(message = "Le message ne peut pas être vide")
        @Size(max = 2000, message = "Le message ne peut pas dépasser 2000 caractères")
        String body
) {}

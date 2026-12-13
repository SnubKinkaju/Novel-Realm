package com.novelrealm.module.discussion.thread;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** A new text for one's own message; nothing else of it changes. */
record UpdateChapterCommentRequest(
        @NotBlank(message = "{MESSAGE_EMPTY}")
        @Size(max = 2000, message = "{MESSAGE_TOO_LONG}")
        String body
) {}

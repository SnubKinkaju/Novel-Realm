package com.novelrealm.module.discussion.thread;

import java.util.List;

import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/**
 * A message under a chapter, or a reply when {@code parentId} names a message of a thread. The author is the
 * signed-in user, never sent by the client. The body may be empty when a GIF comes with it, a rule across fields that
 * the service holds; the server checks again the mentioned users the autocompletion resolved.
 */
record CreateChapterCommentRequest(
        @Size(max = 2000, message = "Le message ne peut pas dépasser 2000 caractères")
        @Nullable String body,

        @Nullable Long parentId,

        @Nullable List<Long> mentionedUserIds,

        @Size(max = 500, message = "URL de GIF trop longue")
        @Nullable String gifUrl,

        @Size(max = 500, message = "URL de GIF trop longue")
        @Nullable String gifPreviewUrl
) {}

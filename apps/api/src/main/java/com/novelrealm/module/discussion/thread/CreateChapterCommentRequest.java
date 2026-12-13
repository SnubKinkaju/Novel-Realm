package com.novelrealm.module.discussion.thread;

import java.util.List;

import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/**
 * A message under a chapter, or a reply when {@code parentId} names a message of a thread. The author is the
 * signed-in user, never sent by the client. The body may be empty when a GIF comes with it, a rule across fields that
 * the service holds; the server checks again the mentioned users the autocompletion resolved. The id and size of the
 * GIF are those the picker received, kept so that other readers can add it to their favourites.
 */
record CreateChapterCommentRequest(
        @Size(max = 2000, message = "{MESSAGE_TOO_LONG}")
        @Nullable String body,

        @Nullable Long parentId,

        @Nullable List<Long> mentionedUserIds,

        @Size(max = 500, message = "{COMMENT_GIF_URL_TOO_LONG}")
        @Nullable String gifUrl,

        @Size(max = 500, message = "{COMMENT_GIF_URL_TOO_LONG}")
        @Nullable String gifPreviewUrl,

        @Size(max = 100, message = "{GIF_ID_TOO_LONG}")
        @Nullable String gifId,

        @PositiveOrZero(message = "{GIF_SIZE_INVALID}")
        @Nullable Integer gifWidth,

        @PositiveOrZero(message = "{GIF_SIZE_INVALID}")
        @Nullable Integer gifHeight
) {}

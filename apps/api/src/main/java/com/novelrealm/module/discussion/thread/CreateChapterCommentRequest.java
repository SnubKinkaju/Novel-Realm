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
        @Size(max = 2000, message = "Le message ne peut pas dépasser 2000 caractères")
        @Nullable String body,

        @Nullable Long parentId,

        @Nullable List<Long> mentionedUserIds,

        @Size(max = 500, message = "URL de GIF trop longue")
        @Nullable String gifUrl,

        @Size(max = 500, message = "URL de GIF trop longue")
        @Nullable String gifPreviewUrl,

        @Size(max = 100, message = "Identifiant de GIF trop long")
        @Nullable String gifId,

        @PositiveOrZero(message = "Taille de GIF invalide")
        @Nullable Integer gifWidth,

        @PositiveOrZero(message = "Taille de GIF invalide")
        @Nullable Integer gifHeight
) {}

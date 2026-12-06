package com.novelrealm.module.passage.comment;

import java.util.List;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/**
 * A comment on a block of the chapter, or a reply when {@code parentId} names a comment of a thread. Only the block
 * index comes from the client: the server hashes the text of the block. The body may be empty when a GIF comes with
 * it, a rule across fields that the service holds. The id and size of the GIF are those the picker received, kept so
 * that other readers can add it to their favourites.
 *
 * <p>{@code spoiler} is an object on purpose: Jackson gives no default to a record component, so a client that leaves
 * out the field, as kotlinx.serialization does with a default value, would fail on a primitive. Missing means no
 * spoiler.
 */
record CreatePassageCommentRequest(
        @NotNull(message = "Le bloc est obligatoire")
        @Min(value = 0, message = "Index de bloc invalide")
        Integer blockIndex,

        @Size(max = 1_000, message = "Le message ne peut pas dépasser 1000 caractères")
        @Nullable String body,

        @Nullable Boolean spoiler,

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
) {
    boolean isSpoiler() {
        return Boolean.TRUE.equals(spoiler);
    }
}

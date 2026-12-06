package com.novelrealm.module.messaging.composition;

import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

public record DirectMessageRequest(
        @NotNull(message = "L’identifiant d’envoi est obligatoire.") UUID clientId,
        @NotNull(message = "Choisissez un type de message.") MessageKind kind,
        @Nullable @Schema(maxLength = 2000) String text,
        @Nullable @Size(max = 2048, message = "L’adresse du GIF dépasse 2 048 caractères.") String gifUrl,
        @Nullable @Size(max = 2048, message = "L’adresse de l’aperçu du GIF dépasse 2 048 caractères.") String gifPreviewUrl,
        @Nullable @Size(max = 100, message = "L’identifiant du GIF dépasse 100 caractères.") String gifId,
        @Nullable @PositiveOrZero(message = "Choisissez un GIF valide.") Integer gifWidth,
        @Nullable @PositiveOrZero(message = "Choisissez un GIF valide.") Integer gifHeight,
        @Nullable @Positive(message = "Choisissez un objet valide.") Long objectId,
        @Nullable @Positive(message = "Choisissez un message valide.") Long replyToId,
        @Nullable @Size(max = 5, message = "Choisissez cinq mentions au maximum.")
        List<@NotNull(message = "Choisissez un membre.") @Positive(message = "Choisissez un membre valide.") Long> mentionedUserIds) {

    public record EditRequest(
            @NotNull(message = "Écrivez un message.") @Schema(maxLength = 2000) String text,
            @Nullable @Size(max = 5, message = "Choisissez cinq mentions au maximum.")
            List<@NotNull(message = "Choisissez un membre.") @Positive(message = "Choisissez un membre valide.") Long> mentionedUserIds) {}
}

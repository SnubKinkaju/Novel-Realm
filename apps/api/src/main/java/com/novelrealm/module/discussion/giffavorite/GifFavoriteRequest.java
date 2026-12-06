package com.novelrealm.module.discussion.giffavorite;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/**
 * A GIF the member marks as a favourite, whole: the search may never return it again, and the picker must still show
 * it. The URLs must be the provider's.
 *
 * @param id the provider's id of the GIF, the same as in the path of a single favourite
 * @param title the provider's title of the GIF, when the client has one
 */
record GifFavoriteRequest(
        @NotBlank(message = "L'identifiant du GIF est obligatoire")
        @Size(max = MAX_ID_LENGTH, message = "L'identifiant du GIF est trop long")
        String id,

        @NotBlank(message = "L'URL du GIF est obligatoire")
        @Size(max = MAX_URL_LENGTH, message = "L'URL du GIF est trop longue")
        String url,

        @NotBlank(message = "L'URL de l'aperçu est obligatoire")
        @Size(max = MAX_URL_LENGTH, message = "L'URL de l'aperçu est trop longue")
        String previewUrl,

        @PositiveOrZero(message = "La largeur du GIF est invalide")
        int width,

        @PositiveOrZero(message = "La hauteur du GIF est invalide")
        int height,

        @Size(max = MAX_TITLE_LENGTH, message = "Le titre du GIF est trop long")
        @Nullable String title
) {

    static final int MAX_ID_LENGTH = 100;
    static final int MAX_URL_LENGTH = 500;
    static final int MAX_TITLE_LENGTH = 200;
}

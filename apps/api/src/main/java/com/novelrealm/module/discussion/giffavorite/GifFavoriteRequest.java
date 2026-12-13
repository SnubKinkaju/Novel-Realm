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
        @NotBlank(message = "{GIF_FAVORITE_ID_REQUIRED}")
        @Size(max = MAX_ID_LENGTH, message = "{GIF_FAVORITE_ID_TOO_LONG}")
        String id,

        @NotBlank(message = "{GIF_URL_REQUIRED}")
        @Size(max = MAX_URL_LENGTH, message = "{GIF_URL_TOO_LONG}")
        String url,

        @NotBlank(message = "{GIF_PREVIEW_URL_REQUIRED}")
        @Size(max = MAX_URL_LENGTH, message = "{GIF_PREVIEW_URL_TOO_LONG}")
        String previewUrl,

        @PositiveOrZero(message = "{GIF_WIDTH_INVALID}")
        int width,

        @PositiveOrZero(message = "{GIF_HEIGHT_INVALID}")
        int height,

        @Size(max = MAX_TITLE_LENGTH, message = "{GIF_TITLE_TOO_LONG}")
        @Nullable String title
) {

    static final int MAX_ID_LENGTH = 100;
    static final int MAX_URL_LENGTH = 500;
    static final int MAX_TITLE_LENGTH = 200;
}

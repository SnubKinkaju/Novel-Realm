package com.novelrealm.module.discussion.giffavorite;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * The favourites a device kept before the server did, sent once, the most recent first. A GIF the member already has
 * keeps its place.
 */
record GifFavoriteImportRequest(
        @NotNull(message = "{GIF_FAVORITES_REQUIRED}")
        @Size(max = GifFavoriteService.MAX_FAVORITES, message = "{GIF_FAVORITE_IMPORT_TOO_LARGE}")
        List<@NotNull @Valid GifFavoriteRequest> gifs
) {}

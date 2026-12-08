package com.novelrealm.module.discussion.giffavorite;

import java.time.Instant;

import org.jspecify.annotations.Nullable;

/** A favourite GIF of the member, with what the picker needs to show it without the provider. */
record GifFavoriteResponse(
        String id,
        String url,
        String previewUrl,
        int width,
        int height,
        @Nullable String title,
        Instant addedAt
) {}

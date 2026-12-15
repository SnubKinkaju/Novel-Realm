package com.novelrealm.module.catalog.novel;

import java.time.Instant;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.novelrealm.module.catalog.edition.EditionResponse;
import com.novelrealm.module.catalog.genre.GenreResponse;

/**
 * A novel with its genres and its rating, for its own page. {@code averageRating} is 0 while nobody has reviewed it:
 * {@code ratingCount} tells "not rated yet" from "rated low". {@code editions} are the sources that publish it, the
 * first stored first.
 */
public record NovelDetailResponse(
        Long id,
        String title,
        String author,
        String description,
        @Nullable String coverImageUrl,
        NovelStatus status,
        Instant createdAt,
        List<GenreResponse> genres,
        double averageRating,
        long ratingCount,
        List<EditionResponse> editions
) {}

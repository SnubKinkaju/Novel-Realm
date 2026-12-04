package com.novelrealm.module.catalog.novel;

import java.time.Instant;
import java.util.List;

import com.novelrealm.module.catalog.genre.GenreResponse;

/**
 * A novel with its genres and its rating, for its own page. {@code averageRating} is 0 while nobody has reviewed it:
 * {@code ratingCount} tells "not rated yet" from "rated low".
 */
public record NovelDetailResponse(
        Long id,
        String title,
        String author,
        String description,
        String coverImageUrl,
        NovelStatus status,
        Instant createdAt,
        List<GenreResponse> genres,
        double averageRating,
        long ratingCount
) {}

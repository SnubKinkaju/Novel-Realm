package com.novelrealm.module.review;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/** The signed-in reader's review of a novel: the rating is required, the text is optional. */
record UpsertReviewRequest(
        @NotNull(message = "La note est obligatoire")
        @Min(value = UpsertReviewRequest.LOWEST_RATING, message = UpsertReviewRequest.RATING_RANGE_MESSAGE)
        @Max(value = UpsertReviewRequest.HIGHEST_RATING, message = UpsertReviewRequest.RATING_RANGE_MESSAGE)
        Integer rating,

        @Size(max = UpsertReviewRequest.MAX_BODY_LENGTH,
                message = "Le commentaire ne peut pas dépasser " + UpsertReviewRequest.MAX_BODY_LENGTH + " caractères")
        @Nullable String body
) {
    static final int LOWEST_RATING = 1;
    static final int HIGHEST_RATING = 5;

    private static final int MAX_BODY_LENGTH = 2_000;
    private static final String RATING_RANGE_MESSAGE = "La note doit être comprise entre 1 et 5";
}

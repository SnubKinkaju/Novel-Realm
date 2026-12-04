package com.novelrealm.module.review;

import java.time.Instant;

import org.jspecify.annotations.Nullable;

import com.novelrealm.module.account.directory.UserCardProjection;

/** A review as the page of a novel shows it: the author is reduced to what displays them, never their email. */
record ReviewResponse(
        Long id,
        Long userId,
        String pseudo,
        @Nullable String avatarUrl,
        int rating,
        @Nullable String body,
        Instant createdAt,
        Instant updatedAt
) {

    static ReviewResponse from(ReviewEntity review, UserCardProjection author) {
        return new ReviewResponse(
                review.getId(),
                author.id(),
                author.pseudo(),
                author.avatarUrl(),
                review.getRating(),
                review.getBody(),
                review.getCreatedAt(),
                review.getUpdatedAt());
    }
}

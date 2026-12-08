package com.novelrealm.module.social.publication;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/**
 * A post: the author's words, at most one attachment (a quote, a review, or one to four uploaded images) and an optional
 * book, a novel or one of its chapters. The server derives the kind from the attachment. {@code spoiler} declares the
 * post a spoiler, veiled for every other member until they reveal it; left out, it is not one. Left out, it stays out of
 * the fingerprint too, so that a retry sent before the field existed still matches its receipt.
 */
public record CreateSocialPostRequest(
        @Nullable @Size(max = 1000, message = "Limitez votre publication à 1 000 caractères.") String text,
        @Nullable @Positive(message = "Identifiant invalide.") Long novelId,
        @Nullable @Positive(message = "Identifiant invalide.") Long chapterId,
        @Nullable @Positive(message = "Identifiant invalide.") Long quoteId,
        @Nullable @Positive(message = "Identifiant invalide.") Long reviewId,
        @Nullable @Size(max = 4, message = "Joignez au plus 4 images.") List<@Valid PostMediaRequest> media,
        @JsonInclude(JsonInclude.Include.NON_NULL) @Nullable Boolean spoiler) {

    /** An uploaded image, and the description a screen reader reads in its place. */
    public record PostMediaRequest(@Positive(message = "Identifiant invalide.") long id,
            @Nullable @Size(max = 500, message = "Limitez la description à 500 caractères.") String alt) {}

    List<PostMediaRequest> images() {
        return media == null ? List.of() : media;
    }

    boolean declaredSpoiler() {
        return Boolean.TRUE.equals(spoiler);
    }

    @Nullable String words() {
        return text == null || text.isBlank() ? null : text.strip();
    }
}

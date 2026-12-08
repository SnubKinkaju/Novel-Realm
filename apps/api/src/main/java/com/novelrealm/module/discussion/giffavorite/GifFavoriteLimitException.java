package com.novelrealm.module.discussion.giffavorite;

/** A favourite past the cap of a member. Answers 409: the member must remove one before adding another. */
class GifFavoriteLimitException extends RuntimeException {

    static final String MESSAGE = "Vous avez atteint la limite de " + GifFavoriteService.MAX_FAVORITES
            + " GIF favoris : retirez-en un pour en ajouter un autre";

    private static final long serialVersionUID = 1L;

    GifFavoriteLimitException() {
        super(MESSAGE);
    }
}

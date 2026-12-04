package com.novelrealm.module.reading.favorite;

class ChapterAlreadyFavoritedException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    ChapterAlreadyFavoritedException(Long chapterId) {
        super("Ce chapitre (id " + chapterId + ") est déjà dans vos favoris");
    }
}

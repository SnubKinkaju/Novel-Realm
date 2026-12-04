package com.novelrealm.module.reading.favorite;

class ChapterFavoriteNotFoundException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    ChapterFavoriteNotFoundException(Long chapterId) {
        super("Ce chapitre (id " + chapterId + ") n'est pas dans vos favoris");
    }
}

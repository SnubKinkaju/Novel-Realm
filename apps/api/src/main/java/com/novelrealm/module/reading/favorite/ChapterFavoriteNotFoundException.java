package com.novelrealm.module.reading.favorite;

import com.novelrealm.module.reading.failure.ReadingErrorKind;

class ChapterFavoriteNotFoundException extends com.novelrealm.platform.web.ApiException {

    private static final long serialVersionUID = 1L;

    ChapterFavoriteNotFoundException(Long chapterId) {
        super(com.novelrealm.module.reading.failure.ReadingErrorKind.FAVORITE_NOT_FOUND);
    }
}

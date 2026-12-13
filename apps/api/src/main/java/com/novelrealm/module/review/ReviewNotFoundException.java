package com.novelrealm.module.review;

class ReviewNotFoundException extends com.novelrealm.platform.web.ApiException {

    private static final long serialVersionUID = 1L;

    ReviewNotFoundException(Long novelId) {
        super(com.novelrealm.module.review.ReviewErrorKind.REVIEW_NOT_FOUND);
    }
}

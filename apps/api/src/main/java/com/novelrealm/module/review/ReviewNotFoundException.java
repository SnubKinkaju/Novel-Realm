package com.novelrealm.module.review;

class ReviewNotFoundException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    ReviewNotFoundException(Long novelId) {
        super("Vous n'avez pas encore donné d'avis sur ce roman (id " + novelId + ")");
    }
}

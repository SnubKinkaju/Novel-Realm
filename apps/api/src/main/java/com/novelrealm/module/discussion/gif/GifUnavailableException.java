package com.novelrealm.module.discussion.gif;

/** The GIF search cannot answer: no provider key, or the provider fails. Answers 503, the app being at no fault. */
class GifUnavailableException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    GifUnavailableException(String message) {
        super(message);
    }
}

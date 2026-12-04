package com.novelrealm.platform.storage;

/** An uploaded image is refused: missing, too large, or not a JPEG, PNG or WebP image. */
public class InvalidUploadException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public InvalidUploadException(String message) {
        super(message);
    }
}

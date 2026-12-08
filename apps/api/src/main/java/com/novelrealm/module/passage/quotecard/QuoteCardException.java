package com.novelrealm.module.passage.quotecard;

import org.springframework.http.HttpStatus;

/** A card refused: its quote is not the reader's, its design does not fit the quote, or its photo comes first. */
class QuoteCardException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final HttpStatus status;

    QuoteCardException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    HttpStatus status() {
        return status;
    }

    /** The quote does not exist or belongs to another reader: both answer the same, as for the quote itself. */
    static QuoteCardException quoteNotFound(long quoteId) {
        return new QuoteCardException(HttpStatus.NOT_FOUND, "Citation introuvable (id " + quoteId + ")");
    }

    static QuoteCardException invalid(String message) {
        return new QuoteCardException(HttpStatus.BAD_REQUEST, message);
    }
}

package com.novelrealm.module.passage.quote;

/**
 * The quote does not exist, or belongs to another reader. Both answer the same, since telling them apart would reveal
 * that someone else keeps this quote.
 */
class QuoteNotFoundException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    QuoteNotFoundException(Long quoteId) {
        super("Citation introuvable (id " + quoteId + ")");
    }
}

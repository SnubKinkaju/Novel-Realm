package com.novelrealm.module.passage.quote;

/**
 * Where a quote stands in the current version of its chapter. {@code alive} is false when its block is gone: the quote
 * stays readable in the collection, but there is nowhere to go back to.
 */
record QuoteAnchorResponse(boolean alive, int blockIndex, Long chapterId, Long novelId) {
}

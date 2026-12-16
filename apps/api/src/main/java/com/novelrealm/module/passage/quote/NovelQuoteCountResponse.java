package com.novelrealm.module.passage.quote;

import org.jspecify.annotations.Nullable;

import com.novelrealm.module.catalog.locator.NovelRefResponse;

/**
 * How many quotes a reader keeps from one novel: the filters of the collection and the counter of a novel page.
 * {@code novelRef} locates the default edition of the novel at its source.
 */
record NovelQuoteCountResponse(Long novelId, String novelTitle, long count, @Nullable NovelRefResponse novelRef) {
}

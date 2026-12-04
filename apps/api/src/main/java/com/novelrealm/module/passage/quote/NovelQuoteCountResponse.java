package com.novelrealm.module.passage.quote;

/** How many quotes a reader keeps from one novel: the filters of the collection and the counter of a novel page. */
record NovelQuoteCountResponse(Long novelId, String novelTitle, long count) {
}

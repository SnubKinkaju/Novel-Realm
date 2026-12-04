package com.novelrealm.module.catalog.browsing;

import com.novelrealm.module.catalog.novel.NovelStatus;

/**
 * A search of the catalogue, every criterion optional and combinable.
 *
 * @param q       a word of the title or of the author, ignoring case
 * @param genreId a genre the novel has
 * @param status  the status of the novel
 * @param sort    {@code recent} (the default), {@code title}, {@code popularity} or {@code rating}, ignoring case; any
 *                other value sorts as {@code recent}
 * @param page    the page, from 0 (the default)
 * @param size    the page size, 20 by default, between 1 and 100
 */
record NovelSearchRequest(String q, Long genreId, NovelStatus status, String sort, Integer page, Integer size) {
}

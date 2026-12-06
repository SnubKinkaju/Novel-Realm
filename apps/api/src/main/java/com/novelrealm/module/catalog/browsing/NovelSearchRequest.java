package com.novelrealm.module.catalog.browsing;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;

import com.novelrealm.module.catalog.novel.NovelCatalogService.SearchCriteria;
import com.novelrealm.module.catalog.novel.NovelCatalogService.SearchOrder;
import com.novelrealm.module.catalog.browsing.NovelSort.NovelSortDirection;
import com.novelrealm.module.catalog.novel.NovelStatus;

/**
 * A search of the catalogue, every criterion optional and combinable.
 *
 * @param q                a word of the title or of the author, ignoring case
 * @param genreId          a genre the novel has
 * @param genreIds         genres the novel has, all of them
 * @param excludedGenreIds genres the novel has none of
 * @param status           the status of the novel
 * @param sort             {@code recent} (the default), {@code title}, {@code popularity} or {@code rating}, ignoring
 *                         case; any other value sorts as {@code recent}
 * @param direction        the direction of the sort; by default ascending for {@code title}, descending otherwise
 * @param page             the page, from 0 (the default)
 * @param size             the page size, 20 by default, between 1 and 100
 */
record NovelSearchRequest(
        @Nullable String q,
        @Nullable Long genreId,
        @Nullable List<Long> genreIds,
        @Nullable List<Long> excludedGenreIds,
        @Nullable NovelStatus status,
        @Nullable String sort,
        @Nullable NovelSortDirection direction,
        @Nullable Integer page,
        @Nullable Integer size) {

    SearchCriteria criteria() {
        List<Long> required = Stream.concat(Stream.ofNullable(genreId), listed(genreIds).stream()).toList();

        return new SearchCriteria(q, status, List.of(), required, listed(excludedGenreIds));
    }

    SearchOrder order() {
        return NovelSort.parse(sort).order(direction);
    }

    private static List<Long> listed(@Nullable List<Long> ids) {
        return Optional.ofNullable(ids).orElse(List.of());
    }
}

package com.novelrealm.module.catalog.browsing;

import java.util.List;

import jakarta.validation.constraints.NotNull;

import org.jspecify.annotations.Nullable;

import com.novelrealm.module.catalog.novel.NovelCatalogService.SearchCriteria;
import com.novelrealm.module.catalog.novel.NovelCatalogService.SearchOrder;
import com.novelrealm.module.catalog.novel.NovelStatus;

record GenreSearchRequest(@NotNull List<Long> genreIds, @Nullable String q, @Nullable NovelStatus status,
                          @Nullable String sort, @Nullable Integer page, @Nullable Integer size) {

    SearchCriteria criteria() {
        return new SearchCriteria(q, status, genreIds);
    }

    SearchOrder order() {
        return NovelSort.parse(sort).order(null);
    }
}

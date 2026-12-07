package com.novelrealm.module.catalog.browsing;

import java.util.Optional;

import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import com.novelrealm.module.catalog.novel.NovelCatalogService;
import com.novelrealm.module.catalog.novel.NovelResponse;

@Service
class NovelSearchService {

    private static final int FIRST_PAGE = 0;
    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MIN_PAGE_SIZE = 1;
    private static final int MAX_PAGE_SIZE = 100;

    private final NovelCatalogService novelCatalogService;

    NovelSearchService(NovelCatalogService novelCatalogService) {
        this.novelCatalogService = novelCatalogService;
    }

    /** The page of the catalogue a search asks for: see {@link NovelSearchRequest} for its defaults and bounds. */
    Page<NovelResponse> search(NovelSearchRequest request) {
        return novelCatalogService.search(request.criteria(), request.order(), page(request.page(), request.size()));
    }

    static PageRequest page(@Nullable Integer number, @Nullable Integer length) {
        int page = Math.max(FIRST_PAGE, Optional.ofNullable(number).orElse(FIRST_PAGE));
        int size = Math.clamp(Optional.ofNullable(length).orElse(DEFAULT_PAGE_SIZE), MIN_PAGE_SIZE,
                MAX_PAGE_SIZE);
        return PageRequest.of(page, size);
    }
}

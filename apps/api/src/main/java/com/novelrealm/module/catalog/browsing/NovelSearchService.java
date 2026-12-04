package com.novelrealm.module.catalog.browsing;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import com.novelrealm.module.catalog.novel.NovelCatalogService;
import com.novelrealm.module.catalog.novel.NovelResponse;

@Service
class NovelSearchService {

    private static final int FIRST_PAGE = 0;
    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MIN_PAGE_SIZE = 1;
    private static final int MAX_PAGE_SIZE = 100;
    private static final Sort NEWEST_FIRST = Sort.by("createdAt").descending();
    private static final Sort BY_TITLE = Sort.by("title").ascending();

    private final NovelCatalogService novelCatalogService;

    NovelSearchService(NovelCatalogService novelCatalogService) {
        this.novelCatalogService = novelCatalogService;
    }

    /** The page of the catalogue a search asks for: see {@link NovelSearchRequest} for its defaults and bounds. */
    Page<NovelResponse> search(NovelSearchRequest request) {
        int page = Math.max(FIRST_PAGE, Optional.ofNullable(request.page()).orElse(FIRST_PAGE));
        int size = Math.clamp(Optional.ofNullable(request.size()).orElse(DEFAULT_PAGE_SIZE), MIN_PAGE_SIZE,
                MAX_PAGE_SIZE);
        PageRequest pageRequest = PageRequest.of(page, size);

        return switch (NovelSort.parse(request.sort())) {
            case RECENT -> novelCatalogService.search(request.q(), request.status(), request.genreId(),
                    pageRequest.withSort(NEWEST_FIRST));
            case TITLE -> novelCatalogService.search(request.q(), request.status(), request.genreId(),
                    pageRequest.withSort(BY_TITLE));
            case POPULARITY -> novelCatalogService.searchByPopularity(request.q(), request.status(),
                    request.genreId(), pageRequest);
            case RATING -> novelCatalogService.searchByRating(request.q(), request.status(), request.genreId(),
                    pageRequest);
        };
    }
}

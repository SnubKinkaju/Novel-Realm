package com.novelrealm.module.catalog.browsing;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.novelrealm.module.catalog.novel.NovelCatalogService;
import com.novelrealm.module.catalog.novel.NovelDetailResponse;
import com.novelrealm.module.catalog.novel.NovelResponse;
import com.novelrealm.platform.web.PageResponse;

@RestController
@RequestMapping("/api/novels")
class NovelController {
    private final NovelSearchService novelSearchService;
    private final NovelCatalogService novelCatalogService;

    NovelController(NovelSearchService novelSearchService, NovelCatalogService novelCatalogService) {
        this.novelSearchService = novelSearchService;
        this.novelCatalogService = novelCatalogService;
    }

    /** The catalogue, searched, filtered, sorted and paged by the query parameters of {@link NovelSearchRequest}. */
    @GetMapping
    PageResponse<NovelResponse> search(@ModelAttribute NovelSearchRequest request) {
        return PageResponse.from(novelSearchService.search(request));
    }

    @GetMapping("/{id}")
    NovelDetailResponse findById(@PathVariable Long id) {
        return novelCatalogService.detail(id);
    }
}

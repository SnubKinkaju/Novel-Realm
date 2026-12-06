package com.novelrealm.module.catalog.chapter;

import java.util.List;

import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.novelrealm.platform.web.RevalidationFilter;

@RestController
@RequestMapping("/api/chapters")
class ChapterController {
    private final ChapterCatalogService chapterCatalogService;

    ChapterController(ChapterCatalogService chapterCatalogService) {
        this.chapterCatalogService = chapterCatalogService;
    }

    /**
     * The chapters of a novel without their text, in reading order. The list names its version by an ETag of its own,
     * so that a client that holds it receives a 304 without the list being read, written or hashed again. A response
     * that renews the session cookie names none: {@link RevalidationFilter} lets no client keep it.
     */
    @GetMapping("/novel/{novelId}")
    ResponseEntity<List<ChapterResponse>> findAllByNovel(@PathVariable Long novelId, HttpServletResponse response) {
        ChapterIndexService.ChapterIndex index = chapterCatalogService.indexOf(novelId);

        if (response.containsHeader(HttpHeaders.SET_COOKIE)) {
            return ResponseEntity.ok(index.chapters());
        }

        return ResponseEntity.ok().eTag(index.tag()).cacheControl(RevalidationFilter.revalidated()).body(index.chapters());
    }

    @GetMapping("/{id}")
    ChapterDetailResponse findById(@PathVariable Long id) {
        return chapterCatalogService.requireDetail(id);
    }
}

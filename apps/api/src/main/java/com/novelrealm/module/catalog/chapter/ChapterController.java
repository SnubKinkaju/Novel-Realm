package com.novelrealm.module.catalog.chapter;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/chapters")
class ChapterController {
    private final ChapterCatalogService chapterCatalogService;

    ChapterController(ChapterCatalogService chapterCatalogService) {
        this.chapterCatalogService = chapterCatalogService;
    }

    /** The chapters of a novel without their text, in reading order. */
    @GetMapping("/novel/{novelId}")
    List<ChapterResponse> findAllByNovel(@PathVariable Long novelId) {
        return chapterCatalogService.chaptersOfNovel(novelId);
    }

    @GetMapping("/{id}")
    ChapterDetailResponse findById(@PathVariable Long id) {
        return chapterCatalogService.requireDetail(id);
    }
}

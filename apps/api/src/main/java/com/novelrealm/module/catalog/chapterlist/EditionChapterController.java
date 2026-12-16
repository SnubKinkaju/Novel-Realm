package com.novelrealm.module.catalog.chapterlist;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The chapters of editions past those the app holds; a read, though a POST for its list of editions. The member comes
 * from the authentication, and each read counts against their limit.
 */
@RestController
@RequestMapping("/api/editions/chapters")
class EditionChapterController {

    private final EditionChapterListService chapterLists;

    EditionChapterController(EditionChapterListService chapterLists) {
        this.chapterLists = chapterLists;
    }

    @PostMapping
    List<EditionChaptersResponse> chaptersAfter(
            @Valid @RequestBody EditionChaptersRequest request, Authentication authentication) {
        return chapterLists.chaptersAfter(authentication.getName(), request);
    }
}

package com.novelrealm.module.library.news;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** What is new for the library of the signed-in member, who comes from the authentication. */
@RestController
@RequestMapping("/api/library/news")
class LibraryNewsController {

    private final LibraryNewsService libraryNewsService;

    LibraryNewsController(LibraryNewsService libraryNewsService) {
        this.libraryNewsService = libraryNewsService;
    }

    /** A read, though a POST for its list of editions. */
    @PostMapping
    LibraryNewsResponse check(@Valid @RequestBody LibraryNewsRequest request, Authentication authentication) {
        return libraryNewsService.check(authentication.getName(), request);
    }

    /** The novels of the library with the edition each is followed through, which an update of the library checks. */
    @GetMapping("/editions")
    List<LibraryEditionResponse> editions(Authentication authentication) {
        return libraryNewsService.editions(authentication.getName());
    }
}

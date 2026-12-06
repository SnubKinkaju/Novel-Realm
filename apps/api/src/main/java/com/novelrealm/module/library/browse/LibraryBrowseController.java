package com.novelrealm.module.library.browse;

import org.jspecify.annotations.Nullable;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.novelrealm.module.library.entry.ReadingStatus;
import com.novelrealm.module.library.browse.LibraryBrowseRequest.LibraryBrowseSort;
import com.novelrealm.module.library.browse.LibraryBrowseRequest.LibrarySortDirection;
import com.novelrealm.module.library.browse.LibraryBrowseRequest.ShelfScopeType;

@RestController
class LibraryBrowseController {
    private final LibraryBrowseService service;

    LibraryBrowseController(LibraryBrowseService service) {
        this.service = service;
    }

    @GetMapping("/api/library/items")
    LibraryBrowseResponse items(@RequestParam(defaultValue = "ALL") ShelfScopeType scope,
            @RequestParam(required = false) @Nullable Long categoryId, @RequestParam(defaultValue = "") String q,
            @RequestParam(required = false) @Nullable ReadingStatus status, @RequestParam(defaultValue = "false") boolean unreadOnly,
            @RequestParam(defaultValue = "ADDED") LibraryBrowseSort sort, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "30") int size,
            @RequestParam(required = false) @Nullable LibrarySortDirection direction,
            @RequestParam(defaultValue = "0") int seed, Authentication auth) {
        return service.browse(auth.getName(),
                new LibraryBrowseRequest(scope, categoryId, q, status, unreadOnly, sort, page, size, direction, seed));
    }
}

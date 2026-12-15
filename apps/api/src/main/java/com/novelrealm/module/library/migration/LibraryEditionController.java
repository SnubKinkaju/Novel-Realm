package com.novelrealm.module.library.migration;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The editions of the library of the signed-in member, who comes from the authentication, and their migration. */
@RestController
@RequestMapping("/api/library")
class LibraryEditionController {

    private final LibraryEditionService editions;
    private final LibraryEditionMoveService moves;

    LibraryEditionController(LibraryEditionService editions, LibraryEditionMoveService moves) {
        this.editions = editions;
        this.moves = moves;
    }

    @GetMapping("/editions")
    List<LibraryNovelEditionResponse> list(Authentication authentication) {
        return editions.list(authentication.getName());
    }

    @GetMapping("/{novelId}/edition")
    LibraryReadingResponse reading(@PathVariable Long novelId, Authentication authentication) {
        return editions.reading(authentication.getName(), novelId);
    }

    @PutMapping("/{novelId}/edition")
    LibraryEditionMoveResponse move(@PathVariable Long novelId, @Valid @RequestBody LibraryEditionMoveRequest request,
            Authentication authentication) {
        return moves.move(authentication.getName(), novelId, request);
    }
}

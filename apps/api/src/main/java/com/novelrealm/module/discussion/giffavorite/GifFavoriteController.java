package com.novelrealm.module.discussion.giffavorite;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * The favourite GIFs of the signed-in member, which follow the member from one phone to the next. Every write is
 * idempotent, so that the app can send again what it did offline.
 */
@RestController
@RequestMapping("/api/me/gif-favorites")
class GifFavoriteController {

    private final GifFavoriteService favoriteService;

    GifFavoriteController(GifFavoriteService favoriteService) {
        this.favoriteService = favoriteService;
    }

    /** The favourites, the most recent first. */
    @GetMapping
    List<GifFavoriteResponse> list(Authentication authentication) {
        return favoriteService.list(authentication.getName());
    }

    @PutMapping("/{gifId}")
    GifFavoriteResponse add(
            @PathVariable String gifId,
            @Valid @RequestBody GifFavoriteRequest gif,
            Authentication authentication) {
        return favoriteService.add(authentication.getName(), gifId, gif);
    }

    @DeleteMapping("/{gifId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void remove(@PathVariable String gifId, Authentication authentication) {
        favoriteService.remove(authentication.getName(), gifId);
    }

    /** The favourites a device kept before the server did, once; answers every favourite afterwards. */
    @PostMapping("/import")
    List<GifFavoriteResponse> importAll(
            @Valid @RequestBody GifFavoriteImportRequest request,
            Authentication authentication) {
        return favoriteService.importAll(authentication.getName(), request);
    }
}

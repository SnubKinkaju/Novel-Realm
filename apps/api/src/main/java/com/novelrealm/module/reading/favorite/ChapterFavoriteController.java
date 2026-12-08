package com.novelrealm.module.reading.favorite;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.responses.ApiResponse;

/** The favorite chapters of the signed-in reader: the user always comes from the authentication, never from the URL. */
@RestController
@RequestMapping("/api/favorites")
class ChapterFavoriteController {

    private final ChapterFavoriteService favoriteService;

    ChapterFavoriteController(ChapterFavoriteService favoriteService) {
        this.favoriteService = favoriteService;
    }

    @GetMapping("/chapters")
    ResponseEntity<List<ChapterFavoriteResponse>> list(Authentication authentication) {
        return ResponseEntity.ok(favoriteService.listForUser(authentication.getName()));
    }

    @GetMapping("/novels/{novelId}")
    ResponseEntity<List<ChapterFavoriteResponse>> listForNovel(
            @PathVariable Long novelId, Authentication authentication) {
        return ResponseEntity.ok(favoriteService.listForNovel(authentication.getName(), novelId));
    }

    /** Idempotent: a chapter bookmarked already answers its bookmark, with 200. */
    @PostMapping("/chapters/{chapterId}")
    @ApiResponse(responseCode = "201", description = "Bookmarked", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "200", description = "Bookmarked already", useReturnTypeSchema = true)
    ResponseEntity<ChapterFavoriteResponse> add(@PathVariable Long chapterId, Authentication authentication) {
        ChapterFavoriteService.FavoriteAddition addition = favoriteService.add(authentication.getName(), chapterId);
        HttpStatus status = addition.created() ? HttpStatus.CREATED : HttpStatus.OK;

        return ResponseEntity.status(status).body(addition.favorite());
    }

    @DeleteMapping("/chapters/{chapterId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void remove(@PathVariable Long chapterId, Authentication authentication) {
        favoriteService.remove(authentication.getName(), chapterId);
    }
}

package com.novelrealm.module.discussion.gif;

import org.jspecify.annotations.Nullable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** The GIF search for signed-in users only, so that the provider quota serves them alone. */
@RestController
@RequestMapping("/api/gifs")
class GifController {

    private static final String DEFAULT_LIMIT = "24";

    private final GifService gifService;

    GifController(GifService gifService) {
        this.gifService = gifService;
    }

    @GetMapping("/availability")
    ResponseEntity<GifAvailabilityResponse> availability() {
        return ResponseEntity.ok(new GifAvailabilityResponse(gifService.isAvailable()));
    }

    @GetMapping("/search")
    ResponseEntity<GifPageResponse> search(
            @RequestParam("q") String query,
            @RequestParam(defaultValue = DEFAULT_LIMIT) int limit,
            @RequestParam(required = false) @Nullable String pos) {
        return ResponseEntity.ok(gifService.search(query, limit, pos));
    }

    @GetMapping("/featured")
    ResponseEntity<GifPageResponse> featured(
            @RequestParam(defaultValue = DEFAULT_LIMIT) int limit,
            @RequestParam(required = false) @Nullable String pos) {
        return ResponseEntity.ok(gifService.featured(limit, pos));
    }
}

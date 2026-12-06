package com.novelrealm.module.discussion.reaction;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** The emoji the reader reacts with most, so that a new phone starts with the reader's favourites. */
@RestController
class ReactionFrequencyController {

    private static final String DEFAULT_LIMIT = "36";

    private final ReactionFrequencyService frequencyService;

    ReactionFrequencyController(ReactionFrequencyService frequencyService) {
        this.frequencyService = frequencyService;
    }

    @GetMapping("/api/me/reactions/frequent")
    ResponseEntity<List<FrequentReactionResponse>> frequent(
            @RequestParam(defaultValue = DEFAULT_LIMIT) int limit,
            Authentication authentication) {
        return ResponseEntity.ok(frequencyService.frequent(authentication.getName(), limit));
    }
}

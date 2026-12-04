package com.novelrealm.module.passage.activity;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

/** The marks in the margin of the reader, and the emojis put on the blocks themselves. */
@RestController
@RequestMapping("/api")
class PassageActivityController {

    private final PassageActivityService activityService;

    PassageActivityController(PassageActivityService activityService) {
        this.activityService = activityService;
    }

    @GetMapping("/chapters/{chapterId}/activity")
    ResponseEntity<ChapterActivityResponse> activity(@PathVariable Long chapterId, Authentication authentication) {
        return ResponseEntity.ok(activityService.activity(authentication.getName(), chapterId));
    }

    @PutMapping("/chapters/{chapterId}/passages/reactions")
    ResponseEntity<PassageReactionResponse> react(
            @PathVariable Long chapterId,
            @Valid @RequestBody ReactToPassageRequest request,
            Authentication authentication) {
        return ResponseEntity.ok(activityService.react(authentication.getName(), chapterId, request));
    }

    @GetMapping("/passages/emojis")
    ResponseEntity<List<String>> emojis() {
        return ResponseEntity.ok(PassageActivityService.QUICK_EMOJIS);
    }
}

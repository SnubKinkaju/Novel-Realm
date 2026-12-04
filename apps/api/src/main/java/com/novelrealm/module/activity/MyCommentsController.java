package com.novelrealm.module.activity;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.novelrealm.platform.web.PageResponse;

/**
 * Everything the signed-in user wrote, under chapters and on passages, the newest first. Each message deletes through
 * its own route, {@code DELETE /api/comments/{id}} or {@code DELETE /api/passages/annotations/{id}}, as its
 * {@code kind} tells.
 */
@RestController
@RequestMapping("/api/users/me/comments")
class MyCommentsController {

    private static final String DEFAULT_PAGE_SIZE = "20";

    private final MyCommentsService myCommentsService;

    MyCommentsController(MyCommentsService myCommentsService) {
        this.myCommentsService = myCommentsService;
    }

    @GetMapping
    ResponseEntity<PageResponse<MyCommentResponse>> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = DEFAULT_PAGE_SIZE) int size,
            Authentication authentication) {
        return ResponseEntity.ok(myCommentsService.list(authentication.getName(), page, size));
    }
}

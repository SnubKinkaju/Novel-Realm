package com.novelrealm.module.social.conversation;

import jakarta.validation.Valid;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.novelrealm.module.social.feed.SocialPostResponse;
import com.novelrealm.platform.web.CursorPageResponse;

@RestController
@RequestMapping("/api/social/posts/{id}")
class PostConversationController {

    private final PostConversationService conversation;

    PostConversationController(PostConversationService conversation) {
        this.conversation = conversation;
    }

    @PutMapping("/reaction")
    SocialPostResponse react(@PathVariable long id, @RequestParam(defaultValue = "false") boolean reveal, Authentication auth) {
        return conversation.react(auth.getName(), id, true, reveal);
    }

    @DeleteMapping("/reaction")
    SocialPostResponse removeReaction(@PathVariable long id, Authentication auth) {
        return conversation.react(auth.getName(), id, false, false);
    }

    @GetMapping("/replies")
    CursorPageResponse<SocialReplyResponse> replies(@PathVariable long id, @RequestParam(defaultValue = "false") boolean reveal,
            @RequestParam(required = false) @Nullable String cursor, @RequestParam(defaultValue = "20") int limit, Authentication auth) {
        return conversation.replies(auth.getName(), id, reveal, cursor, limit);
    }

    @PostMapping("/replies")
    @ResponseStatus(HttpStatus.CREATED)
    SocialReplyResponse reply(@PathVariable long id, @RequestParam(defaultValue = "false") boolean reveal,
            @Valid @RequestBody SocialReplyRequest request, Authentication auth) {
        return conversation.reply(auth.getName(), id, reveal, request);
    }
}

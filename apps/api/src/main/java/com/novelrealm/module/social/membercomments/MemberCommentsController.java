package com.novelrealm.module.social.membercomments;

import org.jspecify.annotations.Nullable;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.novelrealm.module.social.membercomments.MemberCommentResponse.MemberCommentKind;
import com.novelrealm.platform.web.CursorPageResponse;

/**
 * The comments of a member, on their profile. The member always sees them; another member only when the profile is
 * readable and the member chose to show them, else the answer is the one of a missing member.
 */
@RestController
@RequestMapping("/api/members/{id}/comments")
class MemberCommentsController {

    private final MemberCommentsService comments;

    MemberCommentsController(MemberCommentsService comments) {
        this.comments = comments;
    }

    @GetMapping
    CursorPageResponse<MemberCommentResponse> comments(@PathVariable long id, @RequestParam(required = false) @Nullable String cursor,
            @RequestParam(defaultValue = "20") int limit, @RequestParam(defaultValue = "false") boolean preview,
            Authentication auth) {
        return comments.page(auth.getName(), new MemberCommentsRequest(id, preview, cursor, limit));
    }

    @PostMapping("/{kind}/{commentId}/reveal")
    MemberCommentResponse reveal(@PathVariable long id, @PathVariable MemberCommentKind kind, @PathVariable long commentId,
            Authentication auth) {
        return comments.reveal(auth.getName(), id, kind, commentId);
    }
}

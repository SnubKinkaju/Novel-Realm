package com.novelrealm.module.discussion.comment;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

import com.novelrealm.module.discussion.reaction.CommentReactionsResponse;
import com.novelrealm.module.discussion.reaction.ReactToCommentRequest;
import com.novelrealm.module.discussion.vote.CommentVotesResponse;
import com.novelrealm.module.discussion.vote.VoteOnCommentRequest;

/**
 * The emojis and thumbs of the readers on a message under a chapter. Both are PUT: the final state depends on what is
 * sent and on the current state, never on the number of calls, so a double tap does not count twice.
 */
@RestController
@RequestMapping("/api/comments/{commentId}")
class ChapterCommentFeedbackController {

    private final ChapterCommentFeedbackService feedbackService;

    ChapterCommentFeedbackController(ChapterCommentFeedbackService feedbackService) {
        this.feedbackService = feedbackService;
    }

    @PutMapping("/reactions")
    ResponseEntity<CommentReactionsResponse> react(
            @PathVariable Long commentId,
            @Valid @RequestBody ReactToCommentRequest request,
            Authentication authentication) {
        return ResponseEntity.ok(feedbackService.react(authentication.getName(), commentId, request.emoji()));
    }

    @PutMapping("/vote")
    ResponseEntity<CommentVotesResponse> vote(
            @PathVariable Long commentId,
            @Valid @RequestBody VoteOnCommentRequest request,
            Authentication authentication) {
        return ResponseEntity.ok(feedbackService.vote(authentication.getName(), commentId, request.value()));
    }
}

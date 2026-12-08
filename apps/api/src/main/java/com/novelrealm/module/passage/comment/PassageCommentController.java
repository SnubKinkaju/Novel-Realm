package com.novelrealm.module.passage.comment;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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

import jakarta.validation.Valid;

import com.novelrealm.module.discussion.reaction.CommentReactionsResponse;
import com.novelrealm.module.discussion.reaction.ReactToCommentRequest;
import com.novelrealm.module.discussion.reaction.ReactorResponse;
import com.novelrealm.module.discussion.vote.CommentVotesResponse;
import com.novelrealm.module.discussion.vote.VoteOnCommentRequest;

/**
 * The threads hooked to the passages. The block indexes are those of the current version of the chapter, the ones the
 * app displays; moving the stored anchors onto them is the service's business.
 */
@RestController
@RequestMapping("/api")
class PassageCommentController {

    private final PassageThreadService threadService;
    private final PassageCommentService commentService;
    private final PassageCommentFeedbackService feedbackService;

    PassageCommentController(
            PassageThreadService threadService,
            PassageCommentService commentService,
            PassageCommentFeedbackService feedbackService) {
        this.threadService = threadService;
        this.commentService = commentService;
        this.feedbackService = feedbackService;
    }

    @GetMapping("/chapters/{chapterId}/passages/{block}/comments")
    ResponseEntity<List<PassageCommentResponse>> thread(
            @PathVariable Long chapterId, @PathVariable("block") int blockIndex, Authentication authentication) {
        return ResponseEntity.ok(threadService.thread(authentication.getName(), chapterId, blockIndex));
    }

    @PostMapping("/chapters/{chapterId}/passages/comments")
    @ResponseStatus(HttpStatus.CREATED)
    PassageCommentResponse comment(
            @PathVariable Long chapterId,
            @Valid @RequestBody CreatePassageCommentRequest request,
            Authentication authentication) {
        return commentService.comment(authentication.getName(), chapterId, request);
    }

    /** An emoji on a comment of a passage, not on the block: several per reader, from the full keyboard. */
    @PutMapping("/passages/comments/{annotationId}/reactions")
    ResponseEntity<CommentReactionsResponse> reactToComment(
            @PathVariable Long annotationId,
            @Valid @RequestBody ReactToCommentRequest request,
            Authentication authentication) {
        return ResponseEntity.ok(feedbackService.react(authentication.getName(), annotationId, request.emoji()));
    }

    /** Who put which emoji on a comment of a passage, newest first. */
    @GetMapping("/passages/comments/{annotationId}/reactions")
    ResponseEntity<List<ReactorResponse>> commentReactors(
            @PathVariable Long annotationId, Authentication authentication) {
        return ResponseEntity.ok(feedbackService.reactors(authentication.getName(), annotationId));
    }

    @PutMapping("/passages/comments/{annotationId}/vote")
    ResponseEntity<CommentVotesResponse> voteOnComment(
            @PathVariable Long annotationId,
            @Valid @RequestBody VoteOnCommentRequest request,
            Authentication authentication) {
        return ResponseEntity.ok(feedbackService.vote(authentication.getName(), annotationId, request.value()));
    }

    @DeleteMapping("/passages/annotations/{annotationId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable Long annotationId, Authentication authentication) {
        commentService.delete(authentication.getName(), annotationId);
    }
}

package com.novelrealm.module.discussion.comment;

import java.util.List;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.discussion.live.DiscussionChangedEvent;
import com.novelrealm.module.discussion.message.DiscussionErrorKind;
import com.novelrealm.module.discussion.message.EmojiValidator;
import com.novelrealm.module.discussion.message.MessagePostedEvent;
import com.novelrealm.module.discussion.message.ReactionPostedEvent;
import com.novelrealm.module.discussion.message.SourceKind;
import com.novelrealm.module.discussion.reaction.CommentReactionService;
import com.novelrealm.module.discussion.reaction.CommentReactionsResponse;
import com.novelrealm.module.discussion.reaction.CommentReactorService;
import com.novelrealm.module.discussion.reaction.ReactorResponse;
import com.novelrealm.module.discussion.vote.CommentVoteService;
import com.novelrealm.module.discussion.vote.CommentVotesResponse;
import com.novelrealm.platform.web.ApiException;

/**
 * The reactions and votes of the readers on a live message under a chapter, the author's own included. An emoji put,
 * or a vote for, on the message of someone else tells its author, in the transaction of the gesture. A message whose
 * author blocked the reader, or was blocked by them, answers as missing.
 */
@Service
class ChapterCommentFeedbackService {

    private final ChapterCommentRepository commentRepository;
    private final UserDirectoryService userDirectory;
    private final CommentReactionService reactions;
    private final CommentReactorService reactors;
    private final CommentVoteService votes;
    private final ApplicationEventPublisher events;

    ChapterCommentFeedbackService(
            ChapterCommentRepository commentRepository,
            UserDirectoryService userDirectory,
            CommentReactionService reactions,
            CommentReactorService reactors,
            CommentVoteService votes,
            ApplicationEventPublisher events) {
        this.commentRepository = commentRepository;
        this.userDirectory = userDirectory;
        this.reactions = reactions;
        this.reactors = reactors;
        this.votes = votes;
        this.events = events;
    }

    /** @throws ApiException when the message does not exist or is deleted */
    @Transactional
    CommentReactionsResponse react(String email, Long commentId, String emoji) {
        Long readerId = userDirectory.requireIdByEmail(email);
        ChapterCommentEntity comment = requireReachableComment(commentId, readerId);
        CommentReactionsResponse after = reactions.toggle(SourceKind.CHAPTER_COMMENT, commentId, readerId, emoji);

        if (EmojiValidator.sanitize(emoji).filter(after.myReactions()::contains).isPresent()) {
            announceReaction(readerId, comment);
        }

        events.publishEvent(new DiscussionChangedEvent(comment.getChapterId(), SourceKind.CHAPTER_COMMENT, null));

        return after;
    }

    /** @throws ApiException when the message does not exist or is deleted */
    @Transactional(readOnly = true)
    List<ReactorResponse> reactors(String email, Long commentId) {
        requireLiveComment(commentId);

        return reactors.reactors(SourceKind.CHAPTER_COMMENT, commentId, userDirectory.requireIdByEmail(email));
    }

    /** @throws ApiException when the message does not exist or is deleted */
    @Transactional
    CommentVotesResponse vote(String email, Long commentId, int value) {
        Long readerId = userDirectory.requireIdByEmail(email);
        ChapterCommentEntity comment = requireReachableComment(commentId, readerId);
        CommentVotesResponse after = votes.vote(SourceKind.CHAPTER_COMMENT, commentId, readerId, value);

        if (after.myVote() == CommentVotesResponse.VOTE_FOR) {
            announceReaction(readerId, comment);
        }

        events.publishEvent(new DiscussionChangedEvent(comment.getChapterId(), SourceKind.CHAPTER_COMMENT, null));

        return after;
    }

    private ChapterCommentEntity requireReachableComment(Long commentId, Long readerId) {
        // All mutations lock the writer before the message, including reactions to one's own comment.
        userDirectory.lockWriter(readerId);
        ChapterCommentEntity comment = commentRepository.findForInteractionById(commentId)
                .filter(candidate -> !candidate.isDeleted())
                .orElseThrow(() -> new ApiException(DiscussionErrorKind.COMMENT_NOT_FOUND));

        if (userDirectory.blocked(readerId, comment.getUserId())) {
            throw new ApiException(DiscussionErrorKind.COMMENT_NOT_FOUND);
        }

        return comment;
    }

    private ChapterCommentEntity requireLiveComment(Long commentId) {
        return commentRepository.findById(commentId)
                .filter(comment -> !comment.isDeleted())
                .orElseThrow(() -> new ApiException(DiscussionErrorKind.COMMENT_NOT_FOUND));
    }

    private void announceReaction(Long readerId, ChapterCommentEntity comment) {
        if (readerId.equals(comment.getUserId())) {
            return;
        }

        MessagePostedEvent reactedTo = new MessagePostedEvent(
                SourceKind.CHAPTER_COMMENT, comment.getId(), comment.getUserId(), comment.getChapterId(), null,
                comment.getBody());
        events.publishEvent(new ReactionPostedEvent(readerId, reactedTo));
    }
}

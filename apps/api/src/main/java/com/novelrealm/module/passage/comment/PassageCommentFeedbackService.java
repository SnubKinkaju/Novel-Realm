package com.novelrealm.module.passage.comment;

import java.util.List;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.discussion.live.DiscussionChangedEvent;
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
import com.novelrealm.module.passage.annotation.PassageAnchorService.ChapterAnchors;
import com.novelrealm.module.passage.annotation.PassageAnchorService;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity;
import com.novelrealm.module.passage.annotation.PassageAnnotationKind;
import com.novelrealm.module.passage.annotation.PassageAnnotationRepository;
import com.novelrealm.module.passage.annotation.PassageErrorKind;
import com.novelrealm.platform.web.ApiException;

/**
 * The reactions and votes of the readers on a comment of a passage, not on the block it hangs on. Only a comment takes
 * them: a reaction, a quote or a highlight answers as missing. An emoji put, or a vote for, on the comment of someone
 * else tells its author, in the transaction of the gesture. A comment whose author blocked the reader, or was blocked by
 * them, answers as missing.
 */
@Service
class PassageCommentFeedbackService {

    private final PassageAnnotationRepository annotationRepository;
    private final PassageAnchorService anchorService;
    private final UserDirectoryService userDirectory;
    private final CommentReactionService reactions;
    private final CommentReactorService reactors;
    private final CommentVoteService votes;
    private final ApplicationEventPublisher events;

    PassageCommentFeedbackService(
            PassageAnnotationRepository annotationRepository,
            PassageAnchorService anchorService,
            UserDirectoryService userDirectory,
            CommentReactionService reactions,
            CommentReactorService reactors,
            CommentVoteService votes,
            ApplicationEventPublisher events) {
        this.annotationRepository = annotationRepository;
        this.anchorService = anchorService;
        this.userDirectory = userDirectory;
        this.reactions = reactions;
        this.reactors = reactors;
        this.votes = votes;
        this.events = events;
    }

    @Transactional
    CommentReactionsResponse react(String email, Long annotationId, String emoji) {
        Long readerId = userDirectory.requireIdByEmail(email);
        PassageAnnotationEntity comment = requireReachableComment(annotationId, readerId);
        CommentReactionsResponse after = reactions.toggle(SourceKind.PASSAGE_COMMENT, annotationId, readerId, emoji);

        if (EmojiValidator.sanitize(emoji).filter(after.myReactions()::contains).isPresent()) {
            announceReaction(readerId, comment);
        }

        events.publishEvent(new DiscussionChangedEvent(
                comment.getChapterId(), SourceKind.PASSAGE_COMMENT, anchorService.displayedIndexOf(comment).orElse(null)));

        return after;
    }

    @Transactional(readOnly = true)
    List<ReactorResponse> reactors(String email, Long annotationId) {
        requireComment(annotationId);

        return reactors.reactors(SourceKind.PASSAGE_COMMENT, annotationId, userDirectory.requireIdByEmail(email));
    }

    @Transactional
    CommentVotesResponse vote(String email, Long annotationId, int value) {
        Long readerId = userDirectory.requireIdByEmail(email);
        PassageAnnotationEntity comment = requireReachableComment(annotationId, readerId);
        CommentVotesResponse after = votes.vote(SourceKind.PASSAGE_COMMENT, annotationId, readerId, value);

        if (after.myVote() == CommentVotesResponse.VOTE_FOR) {
            announceReaction(readerId, comment);
        }

        events.publishEvent(new DiscussionChangedEvent(
                comment.getChapterId(), SourceKind.PASSAGE_COMMENT, anchorService.displayedIndexOf(comment).orElse(null)));

        return after;
    }

    private PassageAnnotationEntity requireReachableComment(Long annotationId, Long readerId) {
        PassageAnnotationEntity comment = requireComment(annotationId);

        if (userDirectory.blocked(readerId, comment.getUserId())) {
            throw new ApiException(PassageErrorKind.ANNOTATION_NOT_FOUND);
        }

        return comment;
    }

    private PassageAnnotationEntity requireComment(Long annotationId) {
        return annotationRepository.findByIdAndKind(annotationId, PassageAnnotationKind.COMMENT)
                .orElseThrow(() -> new ApiException(PassageErrorKind.ANNOTATION_NOT_FOUND));
    }

    /** The notification opens the block where the comment stands today, else where it was posted. */
    private void announceReaction(Long readerId, PassageAnnotationEntity comment) {
        if (readerId.equals(comment.getUserId())) {
            return;
        }

        ChapterAnchors anchors = anchorService.anchorsOf(comment.getChapterId());
        int resolved = anchors.resolve(comment.getBlockIndex(), comment.getTextHash());
        int blockIndex = resolved == ChapterAnchors.DEAD ? comment.getBlockIndex() : resolved;

        MessagePostedEvent reactedTo = new MessagePostedEvent(
                SourceKind.PASSAGE_COMMENT, comment.getId(), comment.getUserId(), comment.getChapterId(), blockIndex,
                comment.getBody());
        events.publishEvent(new ReactionPostedEvent(readerId, reactedTo));
    }
}

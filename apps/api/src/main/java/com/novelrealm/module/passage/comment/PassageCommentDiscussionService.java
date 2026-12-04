package com.novelrealm.module.passage.comment;

import java.util.List;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import com.novelrealm.module.discussion.mention.MentionResponse;
import com.novelrealm.module.discussion.mention.MentionService;
import com.novelrealm.module.discussion.message.MentionPostedEvent;
import com.novelrealm.module.discussion.message.MessagePostedEvent;
import com.novelrealm.module.discussion.message.ReplyPostedEvent;
import com.novelrealm.module.discussion.message.SourceKind;
import com.novelrealm.module.discussion.reaction.CommentReactionService;
import com.novelrealm.module.discussion.vote.CommentVoteService;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity;

/**
 * What the discussion module keeps of a passage comment: its mentions, reactions and votes, and the notifications its
 * posting sends. It runs in the transaction of the caller, so a comment never exists without them.
 */
@Service
class PassageCommentDiscussionService {

    private final MentionService mentions;
    private final CommentReactionService reactions;
    private final CommentVoteService votes;
    private final ApplicationEventPublisher events;

    PassageCommentDiscussionService(
            MentionService mentions,
            CommentReactionService reactions,
            CommentVoteService votes,
            ApplicationEventPublisher events) {
        this.mentions = mentions;
        this.reactions = reactions;
        this.votes = votes;
        this.events = events;
    }

    /**
     * Attaches the mentions of a comment just saved, and tells the author of the thread it joins of the reply and the
     * mentioned users of their mention, never twice for one message: the reply wins.
     *
     * @param displayedBlockIndex the block as the reader displayed it, which the notification opens
     * @return the mentions kept
     */
    List<MentionResponse> announce(
            PassageAnnotationEntity saved, int displayedBlockIndex, List<Long> mentionedUserIds) {
        MessagePostedEvent message = new MessagePostedEvent(
                SourceKind.PASSAGE_COMMENT, saved.getId(), saved.getUserId(), saved.getChapterId(), displayedBlockIndex,
                saved.getBody());
        List<MentionResponse> kept = mentions.attach(message, mentionedUserIds);

        Long threadAuthorId = saved.isRoot() ? null : saved.getParent().getUserId();

        if (threadAuthorId != null) {
            events.publishEvent(new ReplyPostedEvent(threadAuthorId, message));
        }

        kept.stream()
                .map(MentionResponse::userId)
                .filter(userId -> !userId.equals(threadAuthorId))
                .forEach(userId -> events.publishEvent(new MentionPostedEvent(userId, message)));
        return kept;
    }

    /** Deletes the mentions, reactions and votes of these comments, which no foreign key would cascade. */
    void forget(List<Long> commentIds) {
        mentions.deleteFor(SourceKind.PASSAGE_COMMENT, commentIds);
        reactions.deleteFor(SourceKind.PASSAGE_COMMENT, commentIds);
        votes.deleteFor(SourceKind.PASSAGE_COMMENT, commentIds);
    }
}

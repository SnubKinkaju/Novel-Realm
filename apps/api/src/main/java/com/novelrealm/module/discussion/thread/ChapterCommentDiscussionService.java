package com.novelrealm.module.discussion.thread;

import java.util.List;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import com.novelrealm.module.discussion.comment.ChapterCommentEntity;
import com.novelrealm.module.discussion.mention.MentionService;
import com.novelrealm.module.discussion.mention.MentionResponse;
import com.novelrealm.module.discussion.message.MentionPostedEvent;
import com.novelrealm.module.discussion.message.MessagePostedEvent;
import com.novelrealm.module.discussion.message.ReplyPostedEvent;
import com.novelrealm.module.discussion.message.SourceKind;
import com.novelrealm.module.discussion.reaction.CommentReactionService;
import com.novelrealm.module.discussion.vote.CommentVoteService;

/**
 * What the rest of the discussion keeps of a message under a chapter: its mentions, reactions and votes, and the
 * notifications its posting sends. It runs in the transaction of the caller, so a message never exists without them.
 */
@Service
class ChapterCommentDiscussionService {

    private final MentionService mentions;
    private final CommentReactionService reactions;
    private final CommentVoteService votes;
    private final ApplicationEventPublisher events;

    ChapterCommentDiscussionService(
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
     * Attaches the mentions of a message just saved, and tells the author of the live thread it joins of the reply and
     * the mentioned users of their mention, never twice for one message: the reply wins.
     *
     * @return the mentions kept
     */
    List<MentionResponse> announce(ChapterCommentEntity saved, List<Long> mentionedUserIds) {
        MessagePostedEvent message = new MessagePostedEvent(
                SourceKind.CHAPTER_COMMENT, saved.getId(), saved.getUserId(), saved.getChapterId(), null,
                saved.getBody());
        List<MentionResponse> kept = mentions.attach(message, mentionedUserIds);

        Long threadAuthorId = liveThreadAuthorOf(saved);

        if (threadAuthorId != null) {
            events.publishEvent(new ReplyPostedEvent(threadAuthorId, message));
        }

        kept.stream()
                .map(MentionResponse::userId)
                .filter(userId -> !userId.equals(threadAuthorId))
                .forEach(userId -> events.publishEvent(new MentionPostedEvent(userId, message)));
        return kept;
    }

    /** Deletes the mentions, reactions and votes of these messages, which no foreign key would cascade. */
    void forget(List<Long> messageIds) {
        mentions.deleteFor(SourceKind.CHAPTER_COMMENT, messageIds);
        reactions.deleteFor(SourceKind.CHAPTER_COMMENT, messageIds);
        votes.deleteFor(SourceKind.CHAPTER_COMMENT, messageIds);
    }

    /** The author of the thread a reply joins, unless the root is a tombstone that left the conversation. */
    private static Long liveThreadAuthorOf(ChapterCommentEntity comment) {
        ChapterCommentEntity root = comment.getParent();

        return root == null || root.isDeleted() ? null : root.getUserId();
    }
}

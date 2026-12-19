package com.novelrealm.module.discussion.thread;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import org.jspecify.annotations.Nullable;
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
     * Attaches the mentions of a message just saved, and tells of the reply the author of the live thread it joins and
     * the author of the message it answers, then the mentioned users of their mention: one notification per person
     * and message, the reply winning over the mention.
     *
     * @param repliedTo the message the client answered, a reply of the thread or its root; null for a new thread
     * @return the mentions kept
     */
    List<MentionResponse> announce(ChapterCommentEntity saved, @Nullable ChapterCommentEntity repliedTo,
            @Nullable List<Long> mentionedUserIds) {
        MessagePostedEvent message = new MessagePostedEvent(
                SourceKind.CHAPTER_COMMENT, saved.getId(), saved.getUserId(), saved.getChapterId(), null,
                saved.getBody());
        List<MentionResponse> kept = mentions.attach(message, mentionedUserIds);

        // In the order of the recipients, as every writer of the bells locks them, so that none waits on another.
        Map<Long, Object> notices = new TreeMap<>();
        repliedAuthorsOf(saved, repliedTo)
                .forEach(userId -> notices.put(userId, new ReplyPostedEvent(userId, message)));
        kept.forEach(mention -> notices.putIfAbsent(
                mention.userId(), new MentionPostedEvent(mention.userId(), message)));

        notices.values().forEach(events::publishEvent);

        return kept;
    }

    List<MentionResponse> mentionsOf(long id, long reader) {
        return mentions.mentionsOf(SourceKind.CHAPTER_COMMENT, List.of(id), reader).getOrDefault(id, List.of());
    }

    /** Deletes the mentions, reactions and votes of these messages, which no foreign key would cascade. */
    void forget(List<Long> messageIds) {
        mentions.deleteFor(SourceKind.CHAPTER_COMMENT, messageIds);
        reactions.deleteFor(SourceKind.CHAPTER_COMMENT, messageIds);
        votes.deleteFor(SourceKind.CHAPTER_COMMENT, messageIds);
    }

    /**
     * The author of the thread a reply joins, unless the root is a tombstone that left the conversation, then the
     * author of the reply it answers, each once.
     */
    private static Set<Long> repliedAuthorsOf(ChapterCommentEntity saved, @Nullable ChapterCommentEntity repliedTo) {
        Set<Long> authors = new LinkedHashSet<>();
        ChapterCommentEntity root = saved.getParent();

        if (root != null && !root.isDeleted()) {
            authors.add(root.getUserId());
        }

        if (repliedTo != null && !repliedTo.isRoot()) {
            authors.add(repliedTo.getUserId());
        }

        return authors;
    }
}

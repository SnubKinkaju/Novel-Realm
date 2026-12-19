package com.novelrealm.module.passage.comment;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import org.jspecify.annotations.Nullable;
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
     * Attaches the mentions of a comment just saved, and tells of the reply the author of the thread it joins and the
     * author of the comment it answers, then the mentioned users of their mention: one notification per person and
     * comment, the reply winning over the mention.
     *
     * @param repliedTo the comment the client answered, a reply of the thread or its root; null for a new thread
     * @param displayedBlockIndex the block as the reader displayed it, which the notification opens
     * @return the mentions kept
     */
    List<MentionResponse> announce(
            PassageAnnotationEntity saved, @Nullable PassageAnnotationEntity repliedTo, int displayedBlockIndex,
            @Nullable List<Long> mentionedUserIds) {
        MessagePostedEvent message = new MessagePostedEvent(
                SourceKind.PASSAGE_COMMENT, saved.getId(), saved.getUserId(), saved.getChapterId(), displayedBlockIndex,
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
        return mentions.mentionsOf(SourceKind.PASSAGE_COMMENT, List.of(id), reader).getOrDefault(id, List.of());
    }

    /** Deletes the mentions, reactions and votes of these comments, which no foreign key would cascade. */
    void forget(List<Long> commentIds) {
        mentions.deleteFor(SourceKind.PASSAGE_COMMENT, commentIds);
        reactions.deleteFor(SourceKind.PASSAGE_COMMENT, commentIds);
        votes.deleteFor(SourceKind.PASSAGE_COMMENT, commentIds);
    }

    /** The author of the thread a reply joins, then the author of the reply it answers, each once. */
    private static Set<Long> repliedAuthorsOf(
            PassageAnnotationEntity saved, @Nullable PassageAnnotationEntity repliedTo) {
        Set<Long> authors = new LinkedHashSet<>();
        PassageAnnotationEntity root = saved.getParent();

        if (root != null && !root.isDeleted()) {
            authors.add(root.getUserId());
        }

        if (repliedTo != null && !repliedTo.isRoot()) {
            authors.add(repliedTo.getUserId());
        }

        return authors;
    }
}

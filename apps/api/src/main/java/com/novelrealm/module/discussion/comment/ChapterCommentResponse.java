package com.novelrealm.module.discussion.comment;

import java.time.Instant;
import java.util.List;

import com.novelrealm.module.discussion.mention.MentionResponse;
import com.novelrealm.module.discussion.reaction.EmojiTallyResponse;

/**
 * A message under a chapter as it shows: its author by pseudo and avatar, never by email. {@code mine} comes from the
 * token, so the client needs not know its own id. A deleted message that still has replies comes as a tombstone:
 * {@code deleted} is true, its body, author, mentions, reactions and votes are empty, its replies stay readable.
 * {@code myVote} is +1, -1, or 0 when the reader did not vote.
 */
public record ChapterCommentResponse(
        Long id,
        Long userId,
        String pseudo,
        String avatarUrl,
        String body,
        boolean deleted,
        boolean mine,
        boolean edited,
        Instant createdAt,
        Instant updatedAt,
        List<MentionResponse> mentions,
        String gifUrl,
        String gifPreviewUrl,
        List<EmojiTallyResponse> reactions,
        List<String> myReactions,
        long likes,
        long dislikes,
        int myVote,
        List<ChapterCommentResponse> replies
) {}

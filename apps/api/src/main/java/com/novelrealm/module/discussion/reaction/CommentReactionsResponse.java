package com.novelrealm.module.discussion.reaction;

import java.util.List;

/**
 * The reactions of a message: in its thread, and after a gesture to refresh its chips without reloading the thread.
 *
 * @param reactions the count per emoji, the most used first
 * @param myReactions the emoji the signed-in reader put on the message
 */
public record CommentReactionsResponse(
        Long commentId,
        List<EmojiTallyResponse> reactions,
        List<String> myReactions
) {

    /** A message nobody reacted to. */
    public static CommentReactionsResponse none(Long commentId) {
        return new CommentReactionsResponse(commentId, List.of(), List.of());
    }
}

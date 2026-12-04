package com.novelrealm.module.discussion.vote;

/**
 * The votes of a message: in its thread, and after a gesture to refresh its two thumbs without reloading the thread.
 *
 * @param myVote the vote of the signed-in reader: 1 for, -1 against, 0 without vote
 */
public record CommentVotesResponse(
        Long commentId,
        long likes,
        long dislikes,
        int myVote
) {

    /** The value of {@code myVote} after a vote for: a vote put or switched, never removed. */
    public static final int VOTE_FOR = 1;

    /** A message nobody voted on. */
    public static CommentVotesResponse none(Long commentId) {
        return new CommentVotesResponse(commentId, 0L, 0L, 0);
    }
}

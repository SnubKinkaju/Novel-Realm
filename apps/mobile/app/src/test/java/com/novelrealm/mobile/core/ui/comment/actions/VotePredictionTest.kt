package com.novelrealm.mobile.core.ui.comment.actions

import com.novelrealm.client.model.CommentVotesResponse
import org.junit.Assert.assertEquals
import org.junit.Test

class VotePredictionTest {

    private val neutral = CommentVotesResponse(commentId = 1, dislikes = 2, likes = 5, myVote = 0)

    @Test
    fun aFirstVoteCountsInItsDirection() {
        assertEquals(neutral.copy(likes = 6, myVote = 1), neutral.afterVote(1))
        assertEquals(neutral.copy(dislikes = 3, myVote = -1), neutral.afterVote(-1))
    }

    @Test
    fun theOtherThumbSwitchesTheVoteSinceLikeAndDislikeAreExclusive() {
        val liked = neutral.copy(likes = 6, myVote = 1)

        assertEquals(neutral.copy(likes = 5, dislikes = 3, myVote = -1), liked.afterVote(-1))
    }

    @Test
    fun theSameThumbAgainWithdrawsTheVote() {
        val disliked = neutral.copy(dislikes = 3, myVote = -1)

        assertEquals(neutral, disliked.afterVote(-1))
    }
}

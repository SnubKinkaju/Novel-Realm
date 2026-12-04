package com.novelrealm.mobile.feature.reader.passage.social

import com.novelrealm.client.model.BlockActivityResponse
import com.novelrealm.client.model.CommentReactionsResponse
import com.novelrealm.client.model.CommentVotesResponse
import com.novelrealm.client.model.PassageCommentResponse
import com.novelrealm.mobile.core.data.account.mentionCandidate
import com.novelrealm.mobile.core.data.passage.blockActivity
import com.novelrealm.mobile.core.data.passage.emojiTally
import com.novelrealm.mobile.core.data.passage.passageComment
import com.novelrealm.mobile.core.data.passage.passageReaction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val BLOCK = 4
private const val FIRE = "🔥"
private const val HEART = "❤️"

class PassageSocialUiStateUpdatesTest {

    @Test
    fun aReactionOnABlockWithoutActivityAddsTheBlock() {
        val reaction = passageReaction(BLOCK, listOf(FIRE), listOf(emojiTally(FIRE, 1)))

        val activity = emptyMap<Int, BlockActivityResponse>().withReaction(BLOCK, reaction)

        val expected = blockActivity(BLOCK, reactions = listOf(emojiTally(FIRE, 1)), myReactions = listOf(FIRE))
        assertEquals(mapOf(BLOCK to expected), activity)
    }

    @Test
    fun removingTheLastReactionOfABlockWithoutCommentsDropsItsMark() {
        val before = mapOf(BLOCK to blockActivity(BLOCK, reactions = listOf(emojiTally(FIRE, 1))))

        assertEquals(emptyMap<Int, BlockActivityResponse>(), before.withReaction(BLOCK, passageReaction(BLOCK)))
    }

    @Test
    fun aReactionKeepsTheCommentCountOfTheBlock() {
        val block = blockActivity(BLOCK, commentCount = 2, reactions = listOf(emojiTally(FIRE, 1)))
        val before = mapOf(BLOCK to block)

        val after = before.withReaction(BLOCK, passageReaction(BLOCK))

        assertEquals(mapOf(BLOCK to blockActivity(BLOCK, commentCount = 2)), after)
    }

    @Test
    fun aReactionIsAddedOnlyWhenTheEmojiWasNotTheReadersBefore() {
        val mine = mapOf(BLOCK to blockActivity(BLOCK, myReactions = listOf(FIRE)))
        val answer = passageReaction(BLOCK, myReactions = listOf(FIRE, HEART))

        assertTrue(mine.isReactionAdded(BLOCK, HEART, answer))
        assertFalse(mine.isReactionAdded(BLOCK, FIRE, answer))
        assertFalse(emptyMap<Int, BlockActivityResponse>().isReactionAdded(BLOCK, HEART, passageReaction(BLOCK)))
    }

    @Test
    fun theCommentCountNeverGoesBelowZeroAndAnEmptyBlockLeaves() {
        val before = mapOf(BLOCK to blockActivity(BLOCK, commentCount = 2))

        assertEquals(mapOf(BLOCK to blockActivity(BLOCK, commentCount = 3)), before.withCommentCountChange(BLOCK, 1))
        assertEquals(emptyMap<Int, BlockActivityResponse>(), before.withCommentCountChange(BLOCK, -5))
    }

    @Test
    fun reactionsReplaceThoseOfTheTargetedReplyOnly() {
        val thread = listOf(comment(1, replies = listOf(comment(2), comment(3))))
        val tallies = listOf(emojiTally(HEART, 4))

        val answer = CommentReactionsResponse(commentId = 3, reactions = tallies, myReactions = listOf(HEART))

        val updated = thread.withReactions(answer)

        val expected = listOf(
            comment(1, replies = listOf(comment(2), comment(3).copy(reactions = tallies, myReactions = listOf(HEART)))),
        )

        assertEquals(expected, updated)
    }

    @Test
    fun votesReplaceThoseOfTheTargetedRoot() {
        val thread = listOf(comment(1), comment(5, replies = listOf(comment(6))))

        val updated = thread.withVotes(CommentVotesResponse(commentId = 5, likes = 3, dislikes = 1, myVote = 1))

        val expected = listOf(
            comment(1),
            comment(5, replies = listOf(comment(6))).copy(likes = 3, dislikes = 1, myVote = 1),
        )

        assertEquals(expected, updated)
    }

    @Test
    fun theParticipantsAreTheOtherNamedAuthorsOfTheThreadOnce() {
        val thread = listOf(
            commentBy(1, userId = 10, pseudo = "Alice").copy(replies = listOf(commentBy(2, 11, "Bob"))),
            commentBy(3, userId = 10, pseudo = "Alice"),
            commentBy(4, userId = 12, pseudo = "Moi", mine = true),
            commentBy(5, userId = 13, pseudo = " "),
            comment(6),
        )

        assertEquals(listOf(mentionCandidate(10, "Alice"), mentionCandidate(11, "Bob")), thread.participants())
    }

    @Test
    fun theParticipantsAreCappedAtEight() {
        val thread = (1L..12L).map { id -> commentBy(id, userId = id, pseudo = "Lecteur $id") }

        assertEquals((1L..8L).toList(), thread.participants().map { it.id })
    }
}

internal fun comment(id: Long, replies: List<PassageCommentResponse> = emptyList()): PassageCommentResponse =
    passageComment(id, replies = replies)

internal fun commentBy(id: Long, userId: Long, pseudo: String, mine: Boolean = false): PassageCommentResponse =
    passageComment(id).copy(userId = userId, pseudo = pseudo, mine = mine)

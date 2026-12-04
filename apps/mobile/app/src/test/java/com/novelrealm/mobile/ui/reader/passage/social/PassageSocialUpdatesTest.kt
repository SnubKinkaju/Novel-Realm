package com.novelrealm.mobile.ui.reader.passage.social

import com.novelrealm.mobile.data.remote.dto.account.UserSearchDto
import com.novelrealm.mobile.data.remote.dto.discussion.CommentReactionsDto
import com.novelrealm.mobile.data.remote.dto.discussion.CommentVotesDto
import com.novelrealm.mobile.data.remote.dto.passage.BlockActivityDto
import com.novelrealm.mobile.data.remote.dto.passage.EmojiTallyDto
import com.novelrealm.mobile.data.remote.dto.passage.PassageCommentDto
import com.novelrealm.mobile.data.remote.dto.passage.PassageReactionDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val BLOCK = 4
private const val FIRE = "🔥"
private const val HEART = "❤️"

class PassageSocialUpdatesTest {

    @Test
    fun aReactionOnABlockWithoutActivityAddsTheBlock() {
        val reaction = PassageReactionDto(BLOCK, listOf(FIRE), listOf(EmojiTallyDto(FIRE, 1)))

        val activity = emptyMap<Int, BlockActivityDto>().withReaction(BLOCK, reaction)

        val expected = BlockActivityDto(BLOCK, reactions = listOf(EmojiTallyDto(FIRE, 1)), myReactions = listOf(FIRE))
        assertEquals(mapOf(BLOCK to expected), activity)
    }

    @Test
    fun removingTheLastReactionOfABlockWithoutCommentsDropsItsMark() {
        val before = mapOf(BLOCK to BlockActivityDto(BLOCK, reactions = listOf(EmojiTallyDto(FIRE, 1))))

        assertEquals(emptyMap<Int, BlockActivityDto>(), before.withReaction(BLOCK, PassageReactionDto(BLOCK)))
    }

    @Test
    fun aReactionKeepsTheCommentCountOfTheBlock() {
        val block = BlockActivityDto(BLOCK, commentCount = 2, reactions = listOf(EmojiTallyDto(FIRE, 1)))
        val before = mapOf(BLOCK to block)

        val after = before.withReaction(BLOCK, PassageReactionDto())

        assertEquals(mapOf(BLOCK to BlockActivityDto(BLOCK, commentCount = 2)), after)
    }

    @Test
    fun aReactionIsAddedOnlyWhenTheEmojiWasNotTheReadersBefore() {
        val mine = mapOf(BLOCK to BlockActivityDto(BLOCK, myReactions = listOf(FIRE)))
        val answer = PassageReactionDto(BLOCK, myReactions = listOf(FIRE, HEART))

        assertTrue(mine.isReactionAdded(BLOCK, HEART, answer))
        assertFalse(mine.isReactionAdded(BLOCK, FIRE, answer))
        assertFalse(emptyMap<Int, BlockActivityDto>().isReactionAdded(BLOCK, HEART, PassageReactionDto(BLOCK)))
    }

    @Test
    fun theCommentCountNeverGoesBelowZeroAndAnEmptyBlockLeaves() {
        val before = mapOf(BLOCK to BlockActivityDto(BLOCK, commentCount = 2))

        assertEquals(mapOf(BLOCK to BlockActivityDto(BLOCK, commentCount = 3)), before.withCommentCountChange(BLOCK, 1))
        assertEquals(emptyMap<Int, BlockActivityDto>(), before.withCommentCountChange(BLOCK, -5))
    }

    @Test
    fun reactionsReplaceThoseOfTheTargetedReplyOnly() {
        val thread = listOf(comment(1, replies = listOf(comment(2), comment(3))))
        val tallies = listOf(EmojiTallyDto(HEART, 4))

        val answer = CommentReactionsDto(commentId = 3, reactions = tallies, myReactions = listOf(HEART))

        val updated = thread.withReactions(answer)

        val expected = listOf(
            comment(1, replies = listOf(comment(2), comment(3).copy(reactions = tallies, myReactions = listOf(HEART)))),
        )
        assertEquals(expected, updated)
    }

    @Test
    fun votesReplaceThoseOfTheTargetedRoot() {
        val thread = listOf(comment(1), comment(5, replies = listOf(comment(6))))

        val updated = thread.withVotes(CommentVotesDto(commentId = 5, likes = 3, dislikes = 1, myVote = 1))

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

        assertEquals(listOf(UserSearchDto(10, "Alice"), UserSearchDto(11, "Bob")), thread.participants())
    }

    @Test
    fun theParticipantsAreCappedAtEight() {
        val thread = (1L..12L).map { id -> commentBy(id, userId = id, pseudo = "Lecteur $id") }

        assertEquals((1L..8L).toList(), thread.participants().map { it.id })
    }
}

internal fun comment(id: Long, replies: List<PassageCommentDto> = emptyList()): PassageCommentDto =
    PassageCommentDto(id = id, replies = replies)

internal fun commentBy(id: Long, userId: Long, pseudo: String, mine: Boolean = false): PassageCommentDto =
    PassageCommentDto(id = id, userId = userId, pseudo = pseudo, mine = mine)

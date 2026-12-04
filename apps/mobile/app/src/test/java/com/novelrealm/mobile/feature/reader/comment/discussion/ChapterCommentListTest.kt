package com.novelrealm.mobile.ui.reader.comment.discussion

import com.novelrealm.mobile.data.remote.dto.account.UserSearchDto
import com.novelrealm.mobile.data.remote.dto.discussion.ChapterCommentDto
import com.novelrealm.mobile.data.remote.dto.discussion.CommentReactionsDto
import com.novelrealm.mobile.data.remote.dto.discussion.CommentVotesDto
import com.novelrealm.mobile.data.remote.dto.passage.EmojiTallyDto
import org.junit.Assert.assertEquals
import org.junit.Test

class ChapterCommentTreeTest {

    private val lonelyRoot = ChapterCommentDto(id = 1, userId = 10, pseudo = "Alice", body = "Seul", mine = true)
    private val reply = ChapterCommentDto(id = 21, userId = 30, pseudo = "Carole", body = "Réponse")
    private val answeredRoot =
        ChapterCommentDto(id = 2, userId = 20, pseudo = "Bob", body = "Racine", replies = listOf(reply))
    private val threads = listOf(lonelyRoot, answeredRoot)

    @Test
    fun theNextPageSkipsTheThreadsAlreadyShown() {
        val next = listOf(answeredRoot, ChapterCommentDto(id = 3))

        assertEquals(listOf(1L, 2L, 3L), threads.withNextPage(next).map { it.id })
    }

    @Test
    fun aNewThreadGoesFirstAndAReplyEndsItsThread() {
        val created = ChapterCommentDto(id = 4, body = "Nouveau")

        val newThreads = threads.withCreated(created, rootId = null)
        val answered = threads.withCreated(created, rootId = 2).single { it.id == 2L }

        assertEquals(listOf(4L, 1L, 2L), newThreads.map { it.id })
        assertEquals(listOf(21L, 4L), answered.replies.map { it.id })
    }

    @Test
    fun anEditedRootKeepsItsRepliesAndAnEditedReplyIsReplacedInItsThread() {
        val editedRoot = answeredRoot.copy(body = "Corrigé", replies = emptyList(), edited = true)
        val editedReply = reply.copy(body = "Réponse corrigée", edited = true)

        val afterRootEdit = threads.withReplaced(editedRoot, rootId = null).single { it.id == 2L }
        val afterReplyEdit = threads.withReplaced(editedReply, rootId = 2).single { it.id == 2L }

        assertEquals("Corrigé", afterRootEdit.body)
        assertEquals(listOf(reply), afterRootEdit.replies)
        assertEquals(listOf(editedReply), afterReplyEdit.replies)
    }

    @Test
    fun aDeletedRootWithoutRepliesDisappears() {
        assertEquals(listOf(2L), threads.withoutComment(commentId = 1, rootId = null).map { it.id })
    }

    @Test
    fun aDeletedRootWithRepliesBecomesATombstoneThatKeepsThem() {
        val tombstone = threads.withoutComment(commentId = 2, rootId = null).single { it.id == 2L }

        assertEquals(
            answeredRoot.copy(body = null, deleted = true, mine = false, pseudo = null, avatarUrl = null),
            tombstone,
        )
    }

    @Test
    fun aDeletedReplyLeavesItsThread() {
        val thread = threads.withoutComment(commentId = 21, rootId = 2).single { it.id == 2L }

        assertEquals(emptyList<ChapterCommentDto>(), thread.replies)
    }

    @Test
    fun reactionsAndVotesReachTheMessageTheyConcernAtEitherLevel() {
        val tallies = listOf(EmojiTallyDto("🔥", 2))
        val onReply = threads.withReactions(CommentReactionsDto(commentId = 21, tallies, myReactions = listOf("🔥")))
        val onRoot = threads.withVotes(CommentVotesDto(commentId = 1, likes = 3, dislikes = 1, myVote = 1))

        assertEquals(tallies, onReply.single { it.id == 2L }.replies.single().reactions)
        assertEquals(listOf("🔥"), onReply.single { it.id == 2L }.replies.single().myReactions)
        assertEquals(lonelyRoot, onReply.single { it.id == 1L })
        assertEquals(lonelyRoot.copy(likes = 3, dislikes = 1, myVote = 1), onRoot.single { it.id == 1L })
        assertEquals(answeredRoot, onRoot.single { it.id == 2L })
    }

    @Test
    fun participantsLeaveOutTheReaderTombstonesAndRepeats() {
        val tombstone = ChapterCommentDto(id = 5, userId = 40, pseudo = "Dan", deleted = true)
        val repeat = ChapterCommentDto(id = 6, userId = 20, pseudo = "Bob", body = "Encore")
        val anonymous = ChapterCommentDto(id = 7, userId = null, pseudo = "Personne")

        val participants = (threads + tombstone + repeat + anonymous).participants(limit = 8)

        assertEquals(listOf(UserSearchDto(20, "Bob"), UserSearchDto(30, "Carole")), participants)
    }

    @Test
    fun participantsStopAtTheLimit() {
        val crowd = (1L..12L).map { ChapterCommentDto(id = it, userId = it, pseudo = "Lecteur $it") }

        assertEquals((1L..8L).toList(), crowd.participants(limit = 8).map { it.id })
    }
}

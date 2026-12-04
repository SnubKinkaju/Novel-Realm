package com.novelrealm.mobile.ui.comments

import com.novelrealm.mobile.data.remote.dto.discussion.ChapterCommentDto
import com.novelrealm.mobile.data.remote.dto.discussion.MentionDto
import com.novelrealm.mobile.data.remote.dto.passage.EmojiTallyDto
import com.novelrealm.mobile.data.remote.dto.passage.PassageCommentDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private const val ROOT_AUTHOR = 1L
private const val REPLY_AUTHOR = 2L
private const val THIRD_READER = 3L

class ThreadCommentTest {

    @Test
    fun aChapterCommentKeepsItsRepliesAndMarksTheReactionsOfTheReader() {
        val dto = ChapterCommentDto(
            id = 10,
            userId = ROOT_AUTHOR,
            pseudo = "Alice",
            body = null,
            deleted = true,
            edited = true,
            reactions = listOf(EmojiTallyDto("🔥", 3), EmojiTallyDto("😂", 1)),
            myReactions = listOf("😂"),
            likes = 4,
            dislikes = 1,
            myVote = -1,
            replies = listOf(ChapterCommentDto(id = 11, body = "Oui")),
        )

        val thread = dto.toThreadComment()

        assertEquals("", thread.body)
        assertEquals(true, thread.deleted)
        assertEquals(true, thread.edited)
        assertEquals(
            listOf(ThreadReaction("🔥", 3, mine = false), ThreadReaction("😂", 1, mine = true)),
            thread.reactions,
        )

        assertEquals(4L, thread.likeCount)
        assertEquals(1L, thread.dislikeCount)
        assertEquals(-1, thread.myVote)
        assertEquals(listOf(11L), thread.replies.map { it.id })
        assertEquals("Oui", thread.replies.single().body)
    }

    @Test
    fun aPassageCommentKeepsItsSpoilerFlag() {
        val dto = PassageCommentDto(id = 20, body = "Il meurt", spoiler = true, myReactions = listOf("😢"))

        val thread = dto.toThreadComment()

        assertEquals(true, thread.spoiler)
        assertEquals("Il meurt", thread.body)
        assertEquals(false, thread.deleted)
    }

    @Test
    fun aReplyAimedAtSomeoneElseThanTheRootNamesThatPerson() {
        val reply = reply(mention = MentionDto(userId = THIRD_READER, handle = "carole", pseudo = "Carole"))

        assertEquals("Carole", replyTargetOf(reply, root()))
    }

    @Test
    fun aDeletedAccountIsNamedByTheHandleWrittenInTheMessage() {
        val reply = reply(mention = MentionDto(userId = THIRD_READER, handle = "carole", pseudo = null))

        assertEquals("carole", replyTargetOf(reply, root()))
    }

    @Test
    fun aReplyToTheRootAuthorOrToItselfGetsNoLabel() {
        val toRoot = reply(mention = MentionDto(userId = ROOT_AUTHOR, handle = "alice", pseudo = "Alice"))
        val toItself = reply(mention = MentionDto(userId = REPLY_AUTHOR, handle = "bob", pseudo = "Bob"))
        val withoutMention = reply(mention = null)

        assertNull(replyTargetOf(toRoot, root()))
        assertNull(replyTargetOf(toItself, root()))
        assertNull(replyTargetOf(withoutMention, root()))
    }

    private fun root() =
        ThreadComment(id = 1, userId = ROOT_AUTHOR, pseudo = "Alice", avatarUrl = null, body = "Racine")

    private fun reply(mention: MentionDto?) = ThreadComment(
        id = 2,
        userId = REPLY_AUTHOR,
        pseudo = "Bob",
        avatarUrl = null,
        body = "Réponse",
        mentions = listOfNotNull(mention),
    )
}

package com.novelrealm.mobile.core.ui.comment.thread

import com.novelrealm.mobile.core.ui.comment.message.commentMenuItems
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CommentThreadTest {

    private val root = ThreadComment(id = 1, userId = 1, pseudo = "Alice", avatarUrl = null, body = "Racine")
    private val myReply =
        ThreadComment(id = 2, userId = 2, pseudo = "Bob", avatarUrl = null, body = "Réponse", mine = true)

    @Test
    fun theTogglePagesTheRepliesByFiveThenTenThenFoldsThemAll() {
        assertEquals("Afficher 1 réponse", ReplyPaging(total = 1, shown = 0).label)
        assertEquals("Afficher 18 réponses", ReplyPaging(total = 18, shown = 0).label)
        assertEquals(5, ReplyPaging(total = 18, shown = 0).next())
        assertEquals("Afficher 13 autres réponses", ReplyPaging(total = 18, shown = 5).label)
        assertEquals(15, ReplyPaging(total = 18, shown = 5).next())
        assertEquals("Afficher 1 autre réponse", ReplyPaging(total = 16, shown = 15).label)
        assertEquals(18, ReplyPaging(total = 18, shown = 15).next())
        assertEquals("Masquer les réponses", ReplyPaging(total = 18, shown = 18).label)
        assertEquals(0, ReplyPaging(total = 18, shown = 18).next())
    }

    @Test
    fun boundActionsHandTheReadersOwnMessageAndItsRootToTheThreadActions() {
        val received = mutableListOf<String>()
        val actions = CommentThreadActions(
            onReply = { target, root -> received += "reply ${target.id} in ${root.id}" },
            onDelete = { comment, root -> received += "delete ${comment.id} in ${root.id}" },
            onOpenUser = { userId -> received += "open $userId" },
            onEdit = { comment, root -> received += "edit ${comment.id} in ${root.id}" },
            onToggleReaction = { comment, root, emoji -> received += "react $emoji on ${comment.id} in ${root.id}" },
            onVote = { comment, root, value -> received += "vote $value on ${comment.id} in ${root.id}" },
        )

        val bound = actions.boundTo(myReply, root)
        bound.onReply()
        bound.onDelete?.invoke()
        bound.onOpenUser(7)
        bound.onEdit?.invoke()
        bound.onToggleReaction?.invoke("🔥")
        bound.onVote?.invoke(-1)

        assertEquals(
            listOf(
                "reply 2 in 1",
                "delete 2 in 1",
                "open 7",
                "edit 2 in 1",
                "react 🔥 on 2 in 1",
                "vote -1 on 2 in 1",
            ),
            received,
        )
    }

    @Test
    fun onlyTheAuthorOfAMessageMayEditOrDeleteIt() {
        val actions = CommentThreadActions(
            onReply = { _, _ -> },
            onDelete = { _, _ -> },
            onOpenUser = {},
            onEdit = { _, _ -> },
        )

        val bound = actions.boundTo(root, root)

        assertNull(bound.onEdit)
        assertNull(bound.onDelete)
    }

    @Test
    fun anActionTheSurfaceDoesNotOfferStaysAbsent() {
        val actions = CommentThreadActions(onReply = { _, _ -> }, onDelete = null, onOpenUser = {})

        val bound = actions.boundTo(myReply, root)

        assertNull(bound.onEdit)
        assertNull(bound.onDelete)
        assertNull(bound.onToggleReaction)
        assertNull(bound.onVote)
    }

    @Test
    fun theMenuLeavesReactingAndDislikingToTheMessageItself() {
        val actions = CommentThreadActions(
            onReply = { _, _ -> },
            onDelete = { _, _ -> },
            onOpenUser = {},
            onEdit = { _, _ -> },
            onToggleReaction = { _, _, _ -> },
            onVote = { _, _, _ -> },
        ).boundTo(myReply, root)

        val labels = commentMenuItems(myReply, actions) {}.map { it.label }

        assertEquals(listOf("Répondre", "Copier le texte", "Modifier", "Supprimer"), labels)
    }

    @Test
    fun aVoteFromTheServerLandsOnTheReplyItConcerns() {
        val thread = root.copy(replies = listOf(myReply))
        val before = requireNotNull(thread.votesOf(myReply.id))

        val updated = thread.withVotes(before.copy(likes = 3, dislikes = 1, myVote = -1))

        val reply = updated.replies.single()
        assertEquals(Triple(3L, 1L, -1), Triple(reply.likeCount, reply.dislikeCount, reply.myVote))
        assertEquals(0L, updated.likeCount)
    }
}

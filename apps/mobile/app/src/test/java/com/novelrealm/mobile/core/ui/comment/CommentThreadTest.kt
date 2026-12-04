package com.novelrealm.mobile.core.ui.comment

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CommentThreadTest {

    private val root = ThreadComment(id = 1, userId = 1, pseudo = "Alice", avatarUrl = null, body = "Racine")
    private val myReply =
        ThreadComment(id = 2, userId = 2, pseudo = "Bob", avatarUrl = null, body = "Réponse", mine = true)

    @Test
    fun theToggleCountsTheFoldedRepliesAndOffersToHideThemOnceUnfolded() {
        assertEquals("Afficher 1 réponse", repliesToggleLabel(count = 1, expanded = false))
        assertEquals("Afficher 3 réponses", repliesToggleLabel(count = 3, expanded = false))
        assertEquals("Masquer les réponses", repliesToggleLabel(count = 3, expanded = true))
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
        val actions = CommentThreadActions(onReply = { _, _ -> }, onDelete = { _, _ -> }, onOpenUser = {})

        val bound = actions.boundTo(myReply, root)

        assertNull(bound.onEdit)
        assertNull(bound.onToggleReaction)
        assertNull(bound.onVote)
    }
}

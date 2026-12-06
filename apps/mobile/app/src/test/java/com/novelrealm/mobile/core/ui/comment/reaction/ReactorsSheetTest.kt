package com.novelrealm.mobile.core.ui.comment.reaction

import com.novelrealm.client.model.ReactorResponse
import org.junit.Assert.assertEquals
import org.junit.Test

class ReactorsSheetTest {

    @Test
    fun opensOnEveryReactionThenOneTabPerEmojiMostPutFirst() {
        val newestFirst = listOf(reactor("😂", 4), reactor("🔥", 3), reactor("❤️", 2), reactor("🔥", 1))

        val tabs = reactorTabs(newestFirst)

        assertEquals(
            listOf(ReactorTab(null, 4), ReactorTab("🔥", 2), ReactorTab("❤️", 1), ReactorTab("😂", 1)),
            tabs,
        )
    }

    @Test
    fun emojiPutAsOftenFollowTheirFirstUse() {
        val newestFirst = listOf(reactor("😂", 3), reactor("❤️", 2), reactor("🔥", 1))

        assertEquals(listOf("🔥", "❤️", "😂"), reactorTabs(newestFirst).mapNotNull { it.emoji })
    }

    @Test
    fun aMessageWithoutReactionHasOnlyTheTabOfEveryReaction() {
        assertEquals(listOf(ReactorTab(null, 0)), reactorTabs(emptyList()))
    }

    private fun reactor(emoji: String, userId: Long) =
        ReactorResponse(avatarUrl = null, emoji = emoji, mine = false, pseudo = "reader$userId", userId = userId)
}

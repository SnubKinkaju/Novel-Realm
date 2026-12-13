package com.novelrealm.mobile.feature.messages.bubble

import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.UiText
import org.junit.Assert.assertEquals
import org.junit.Test

class ReplyQuoteTest {
    @Test
    fun theLabelSaysWhoAnswersWhom() {
        assertEquals(UiText.Resource(R.string.messages_bubble_reply_to_peer, listOf("Lea")),
            replyLabel(mine = true, quotesMine = false, peer = "Lea"))
        assertEquals(UiText.Resource(R.string.messages_bubble_reply_from_peer, listOf("Lea")),
            replyLabel(mine = false, quotesMine = true, peer = "Lea"))
        assertEquals(UiText.Resource(R.string.messages_bubble_reply_to_own_message),
            replyLabel(mine = true, quotesMine = true, peer = "Lea"))
        assertEquals(UiText.Resource(R.string.messages_bubble_reply_peer_to_own, listOf("Lea")),
            replyLabel(mine = false, quotesMine = false, peer = "Lea"))
    }
}

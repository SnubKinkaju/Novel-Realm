package com.novelrealm.mobile.feature.messages.bubble

import org.junit.Assert.assertEquals
import org.junit.Test

class ReplyQuoteTest {
    @Test
    fun theLabelSaysWhoAnswersWhom() {
        assertEquals("Vous avez répondu à Lea", replyLabel(mine = true, quotesMine = false, peer = "Lea"))
        assertEquals("Lea vous a répondu", replyLabel(mine = false, quotesMine = true, peer = "Lea"))
        assertEquals("Vous avez répondu à votre message", replyLabel(mine = true, quotesMine = true, peer = "Lea"))
        assertEquals("Lea a répondu à son message", replyLabel(mine = false, quotesMine = false, peer = "Lea"))
    }
}

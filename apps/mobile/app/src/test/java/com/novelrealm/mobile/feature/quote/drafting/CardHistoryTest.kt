package com.novelrealm.mobile.feature.quote.drafting

import com.novelrealm.mobile.core.data.quotecard.CardLook
import com.novelrealm.mobile.core.data.quotecard.CardTemplateId
import com.novelrealm.mobile.core.data.quotecard.QuoteCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

private fun card(text: String) = QuoteCard(CardLook(CardTemplateId.VOILE), rewrite = text)

class CardHistoryTest {
    @Test
    fun undoesThenRedoesAChange() {
        val history = CardHistory()
        history.push(card("a"))

        assertEquals(card("a"), history.undo(card("b")))
        assertEquals(card("b"), history.redo(card("a")))
        assertNull(history.redo(card("b")))
    }

    @Test
    fun aNewChangeClearsTheRedoStack() {
        val history = CardHistory()
        history.push(card("a"))
        history.undo(card("b"))
        history.push(card("a"))

        assertFalse(history.canRedo)
    }

    @Test
    fun theKeystrokesOfOneKeyboardSessionMakeOneStep() {
        val history = CardHistory()
        listOf("a", "ab", "abc").forEach { history.push(card(it), "rewrite") }

        assertEquals(card("a"), history.undo(card("abcd")))
        assertFalse(history.canUndo)
    }

    @Test
    fun keepsTheFiftyLatestSteps() {
        val history = CardHistory()
        repeat(60) { history.push(card("$it")) }

        var last: QuoteCard? = null
        var steps = 0

        while (history.canUndo) {
            last = history.undo(card("now"))
            steps++
        }

        assertEquals(50, steps)
        assertEquals(card("10"), last)
    }
}

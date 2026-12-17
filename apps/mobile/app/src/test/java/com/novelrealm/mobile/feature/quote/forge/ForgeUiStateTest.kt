package com.novelrealm.mobile.feature.quote.forge

import com.novelrealm.mobile.core.data.passage.CardPassage
import com.novelrealm.mobile.core.data.quotecard.CardLook
import com.novelrealm.mobile.core.data.quotecard.CardTemplateId
import com.novelrealm.mobile.core.data.quotecard.QuoteCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ForgeUiStateTest {
    private val card = QuoteCard(look = CardLook(CardTemplateId.VOILE))
    private val saving = ForgeUiState(CardPassage("Le monde se tait.", 3, "Shadow Slave", null, 9, "Wishful Thinking"),
        card = card, saving = true)

    @Test
    fun savingAndRestoringLooksStayQuiet() {
        assertNull(lookNotice(LookCommand.Save, 1) {})
        assertNull(lookNotice(LookCommand.Restore(card.look, 2), 2) {})
    }

    @Test
    fun undoPutsARemovedLookBackAtItsOriginalPosition() {
        val actions = mutableListOf<ForgeAction>()
        val notice = requireNotNull(lookNotice(LookCommand.Remove(card.look, 2), 1) { actions.add(it) })

        notice.second()

        assertEquals(listOf(ForgeAction.Looks(LookCommand.Restore(card.look, 2))), actions)
    }

    @Test
    fun aSavedCardClosesTheForge() {
        val state = saving.saved(card, done = true, compose = false)

        assertEquals(listOf(true, false, false), listOf(state.closing, state.composing, state.saving))
        assertEquals(card, state.kept)
    }

    @Test
    fun aCardThatCouldNotBeWrittenKeepsTheForgeOpen() {
        val state = saving.saved(card, done = false, compose = false)

        assertEquals(listOf(false, null), listOf(state.closing, state.kept))
    }

    @Test
    fun publishingGoesOnToTheComposerRatherThanClose() {
        val state = saving.saved(card, done = true, compose = true)

        assertEquals(listOf(false, true), listOf(state.closing, state.composing))
    }

    @Test
    fun theCloseHappensOnce() {
        val state = saving.saved(card, done = true, compose = false).reduce(ForgeAction.Consumed(ForgeEvent.CLOSE))

        assertEquals(false, state.closing)
    }
}

package com.novelrealm.mobile.core.ui.mention

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MentionDraftStateTest {

    @Test
    fun activeMentionQueryReturnsTheTokenTypedAfterAnAtThatOpensAWord() {
        assertEquals("", activeMentionQuery("@"))
        assertEquals("Jea", activeMentionQuery("Merci @Jea"))
        assertEquals("Jean Pierre", activeMentionQuery("@Jean Pierre"))
    }

    @Test
    fun activeMentionQueryIgnoresAnAtInsideAWord() {
        assertNull(activeMentionQuery("écris à email@exemple.fr"))
    }

    @Test
    fun activeMentionQueryIgnoresDraftsWithoutAtOrWithALineBreakAfterIt() {
        assertNull(activeMentionQuery("bonjour"))
        assertNull(activeMentionQuery("@Jean\nla suite"))
    }

    @Test
    fun activeMentionQueryStopsPastThirtyCharacters() {
        assertEquals("a".repeat(30), activeMentionQuery("@" + "a".repeat(30)))
        assertNull(activeMentionQuery("@" + "a".repeat(31)))
    }

    @Test
    fun activeMentionTokenReadsUpToTheCaretAndSaysWhereItsAtStands() {
        assertEquals(MentionToken(start = 6, query = "Jea"), activeMentionToken("Merci @Jean !", caret = 10))
        assertEquals(MentionToken(start = 0, query = ""), activeMentionToken("@Jean", caret = 1))
        assertNull(activeMentionToken("Merci @Jean", caret = 3))
    }

    @Test
    fun applyMentionReplacesTheLastTokenWithThePseudoAndASpace() {
        assertEquals("Merci @Jean-Pierre ", applyMention("Merci @Jea", "Jean-Pierre"))
        assertEquals("@Ana et @Bob ", applyMention("@Ana et @B", "Bob"))
    }

    @Test
    fun applyMentionLeavesADraftWithoutAtUnchanged() {
        assertEquals("bonjour", applyMention("bonjour", "Jean"))
    }

    @Test
    fun pickingInTheMiddleReplacesOnlyTheTokenAndPlacesTheCaretBeforeTheFollowingWords() {
        val draft = "Merci @Alix pour @Basile"

        assertEquals(MentionEdit("Merci @Alice pour @Basile", 13), replaceMention(draft, 9, "Alice"))
        assertEquals(MentionEdit("Merci @Alix pour @Basile", 2), replaceMention(draft, 2, "Alice"))
        assertEquals(MentionEdit("@Alice !", 7), replaceMention("@AliceX !", 3, "Alice"))
        assertEquals(MentionEdit("@Jean Pierre arrive", 13), replaceMention("@Jean Pierre arrive", 4, "Jean Pierre"))
        assertEquals(MentionEdit("@Alice, oui", 6), replaceMention("@Al, oui", 3, "Alice"))
    }
}

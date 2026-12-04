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
    fun applyMentionReplacesTheLastTokenWithThePseudoAndASpace() {
        assertEquals("Merci @Jean-Pierre ", applyMention("Merci @Jea", "Jean-Pierre"))
        assertEquals("@Ana et @Bob ", applyMention("@Ana et @B", "Bob"))
    }

    @Test
    fun applyMentionLeavesADraftWithoutAtUnchanged() {
        assertEquals("bonjour", applyMention("bonjour", "Jean"))
    }
}

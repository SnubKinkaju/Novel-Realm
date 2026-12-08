package com.novelrealm.mobile.core.ui.novel

import com.novelrealm.mobile.core.designsystem.badge.display
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NovelGridOverlayTest {

    @Test
    fun unreadCountLabelCapsPastNineHundredNinetyNine() {
        assertEquals("12", unreadBadge(12).display())
        assertEquals("999", unreadBadge(999).display())
        assertEquals("999+", unreadBadge(1_000).display())
    }

    @Test
    fun partialReadFractionKeepsOnlyAStartedAndUnfinishedReading() {
        assertEquals(0.4f, partialReadFraction(0.4f))
        assertNull(partialReadFraction(null))
        assertNull(partialReadFraction(0f))
        assertNull(partialReadFraction(1f))
    }

    @Test
    fun libraryHeartDescriptionSaysWhatATapDoes() {
        assertEquals("Dans votre bibliothèque", libraryHeartDescription(inLibrary = true, actionable = false))
        assertEquals("Retirer de votre bibliothèque", libraryHeartDescription(inLibrary = true, actionable = true))
        assertEquals("Ajouter à votre bibliothèque", libraryHeartDescription(inLibrary = false, actionable = true))
    }
}

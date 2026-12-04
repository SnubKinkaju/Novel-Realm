package com.novelrealm.mobile.core.ui.novel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NovelGridOverlayTest {

    @Test
    fun unreadCountLabelCapsPastNineHundredNinetyNine() {
        assertEquals("12", unreadCountLabel(12))
        assertEquals("999", unreadCountLabel(999))
        assertEquals("999+", unreadCountLabel(1_000))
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
        assertEquals("Déjà dans ta bibliothèque", libraryHeartDescription(inLibrary = true, actionable = false))
        assertEquals("Retirer de ta bibliothèque", libraryHeartDescription(inLibrary = true, actionable = true))
        assertEquals("Ajouter à ta bibliothèque", libraryHeartDescription(inLibrary = false, actionable = true))
    }
}

package com.novelrealm.mobile.core.designsystem.veil

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NrVeilReasonTest {
    @Test
    fun whatTheServerWithheldIsBeyondTheReadingEvenWhenItIsMarked() {
        assertEquals(NrVeilReason.Beyond, veilOf(withheld = true, marked = true))
        assertEquals("Au-delà de votre lecture", veilOf(withheld = true, marked = false)?.label)
    }

    @Test
    fun anOpenItemItsAuthorMarkedKeepsTheVeilOfASpoiler() {
        assertEquals(NrVeilReason.Marked, veilOf(withheld = false, marked = true))
        assertEquals("Spoiler", NrVeilReason.Marked.label)
    }

    @Test
    fun theViewersOwnItemsTheOnesTheyRevealedAndTheUnmarkedOnesShow() {
        assertNull(veilOf(withheld = false, marked = true, mine = true))
        assertNull(veilOf(withheld = false, marked = true, revealed = true))
        assertNull(veilOf(withheld = false, marked = false))
    }

    @Test
    fun aRevealKeepsTheVeilOfWhatTheServerStillWithholds() {
        assertEquals(NrVeilReason.Beyond, veilOf(withheld = true, marked = true, revealed = true))
    }
}

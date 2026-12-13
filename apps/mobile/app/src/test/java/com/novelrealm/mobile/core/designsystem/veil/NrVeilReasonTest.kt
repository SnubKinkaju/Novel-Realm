package com.novelrealm.mobile.core.designsystem.veil

import com.novelrealm.mobile.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NrVeilReasonTest {
    @Test
    fun whatTheServerWithheldIsBeyondTheReadingEvenWhenItIsMarked() {
        assertEquals(NrVeilReason.Beyond, veilOf(withheld = true, marked = true))
        assertEquals(R.string.kit_spoiler_beyond_label, veilOf(withheld = true, marked = false)?.label)
    }

    @Test
    fun anOpenItemItsAuthorMarkedKeepsTheVeilOfASpoiler() {
        assertEquals(NrVeilReason.Marked, veilOf(withheld = false, marked = true))
        assertEquals(R.string.common_spoiler_label, NrVeilReason.Marked.label)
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

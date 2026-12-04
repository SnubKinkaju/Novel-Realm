package com.novelrealm.mobile.ui.account

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountDeletionTest {

    @Test
    fun thePseudoTypedAgainConfirmsTheDeletionDespiteSurroundingSpaces() {
        assertTrue(confirmsDeletion(typed = "  Lia ", pseudo = "Lia"))
        assertFalse(confirmsDeletion(typed = "lia", pseudo = "Lia"))
    }

    @Test
    fun anUnknownPseudoNeverConfirmsTheDeletion() {
        assertFalse(confirmsDeletion(typed = "", pseudo = ""))
    }
}

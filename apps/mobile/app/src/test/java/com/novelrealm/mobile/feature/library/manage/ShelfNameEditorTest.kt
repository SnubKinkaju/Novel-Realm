package com.novelrealm.mobile.feature.library.manage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ShelfNameEditorTest {
    private val request = ShelfNameRequest(title = "Nouvelle étagère", taken = listOf("Fantasy", "À relire"))

    @Test
    fun aNameAlreadyTakenIsRefusedWhateverItsCase() {
        assertEquals("Une étagère porte déjà ce nom", shelfNameProblem(" fantasy ", request))
    }

    @Test
    fun aFreeOrBlankNameRaisesNoProblem() {
        assertNull(shelfNameProblem("Voyages", request))
        assertNull(shelfNameProblem("  ", request))
    }
}

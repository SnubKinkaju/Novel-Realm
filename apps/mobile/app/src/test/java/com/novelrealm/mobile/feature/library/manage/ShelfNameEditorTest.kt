package com.novelrealm.mobile.feature.library.manage

import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.UiText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ShelfNameEditorTest {
    private val request = ShelfNameRequest(title = UiText.Resource(R.string.library_shelf_add_title),
        taken = listOf("Fantasy", "À relire"))

    @Test
    fun aNameAlreadyTakenIsRefusedWhateverItsCase() {
        assertEquals(UiText.Resource(R.string.library_shelf_name_taken_error),
            shelfNameProblem(" fantasy ", request))
    }

    @Test
    fun aFreeOrBlankNameRaisesNoProblem() {
        assertNull(shelfNameProblem("Voyages", request))
        assertNull(shelfNameProblem("  ", request))
    }
}

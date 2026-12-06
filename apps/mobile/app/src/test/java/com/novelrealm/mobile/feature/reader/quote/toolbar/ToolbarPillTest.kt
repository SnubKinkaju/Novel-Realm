package com.novelrealm.mobile.feature.reader.quote.toolbar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ToolbarPillTest {

    @Test
    fun aQuoteWithinTheLimitNeedsNoNotice() {
        assertNull(toolbarNotice(error = null, length = 500))
    }

    @Test
    fun aQuoteOverTheLimitSaysSoWithItsCount() {
        assertEquals(ToolbarNotice("Trop long pour une citation", "612 / 500"), toolbarNotice(null, 612))
    }

    @Test
    fun aFailedSaveSpeaksBeforeTheLimit() {
        assertEquals(ToolbarNotice("Connexion perdue", null), toolbarNotice("Connexion perdue", 612))
    }
}

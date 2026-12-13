package com.novelrealm.mobile.feature.reader.quote.toolbar

import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.UiText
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
        assertEquals(ToolbarNotice(UiText.Resource(R.string.reader_quote_too_long_error),
            UiText.Resource(R.string.reader_quote_length_count, listOf(612, 500))), toolbarNotice(null, 612))
    }

    @Test
    fun aFailedSaveSpeaksBeforeTheLimit() {
        assertEquals(ToolbarNotice(UiText.Raw("Connexion perdue"), null),
            toolbarNotice(UiText.Raw("Connexion perdue"), 612))
    }
}

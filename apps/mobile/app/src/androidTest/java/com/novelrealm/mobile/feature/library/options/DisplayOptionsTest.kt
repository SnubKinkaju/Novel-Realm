package com.novelrealm.mobile.feature.library.options

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.novelrealm.mobile.core.data.library.display.LibraryDisplay
import com.novelrealm.mobile.core.data.library.display.LibraryLayout
import com.novelrealm.mobile.core.designsystem.theme.NovelRealmTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class DisplayOptionsTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun longFrenchLayoutNameWrapsAndRemainsSelectableAtDoubleSizeInRtl() {
        val display = LibraryDisplay()
        var selected = display.layout

        compose.setContent {
            NovelRealmTheme {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f),
                    LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Column(Modifier.width(300.dp)) { DisplayOptions(display) { selected = it.layout } }
                }
            }
        }

        val compact = compose.onNodeWithText(text(LibraryLayout.labels.getValue(LibraryLayout.COMPACT)))
            .fetchSemanticsNode().boundsInRoot
        val cover = compose.onNodeWithText(text(LibraryLayout.labels.getValue(LibraryLayout.COVER_ONLY)))
        assertTrue(cover.fetchSemanticsNode().boundsInRoot.top >= compact.bottom)
        cover.performClick()

        assertEquals(LibraryLayout.COVER_ONLY, selected)
    }
}

private fun text(id: Int): String = InstrumentationRegistry.getInstrumentation().targetContext.getString(id)

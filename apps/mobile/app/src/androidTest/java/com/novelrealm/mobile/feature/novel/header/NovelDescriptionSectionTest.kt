package com.novelrealm.mobile.feature.novel.header

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import androidx.compose.ui.unit.dp
import com.novelrealm.client.model.GenreResponse
import com.novelrealm.mobile.core.data.catalog.novelDetailResponse
import com.novelrealm.mobile.core.designsystem.theme.NovelRealmTheme
import com.novelrealm.mobile.R
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class NovelDescriptionSectionTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun expandingPlacesTheLastGenreOnAnotherLineAndKeepsItsMenuUsable() {
        val names = listOf("Fantasy", "Littérature fantastique et récits de voyages", "Aventure", "Imaginaire")
        val genres = names.mapIndexed { index, name -> GenreResponse(index.toLong(), name) }
        val novel = novelDetailResponse(1).copy(description = "Un long voyage en mer.", genres = genres)
        compose.setContent {
            NovelRealmTheme {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f),
                    LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Box(Modifier.width(240.dp)) { NovelDescriptionSection(novel) {} }
                }
            }
        }

        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(names.lastIndex)
        compose.onNodeWithText(names.last()).assertIsDisplayed()
        compose.onNodeWithContentDescription(appString(R.string.novel_description_expand_description)).performClick()

        compose.onNodeWithText(names[1]).assertIsDisplayed()

        val first = compose.onNodeWithText(names.first()).fetchSemanticsNode().boundsInRoot
        val last = compose.onNodeWithText(names.last()).fetchSemanticsNode().boundsInRoot
        assertTrue(last.top >= first.bottom)

        compose.onNodeWithText(names.last()).performClick()
        compose.onNodeWithText(appString(com.novelrealm.mobile.R.string.common_search)).assertExists()
        compose.onNodeWithText(appString(R.string.novel_copy_genre_label)).assertExists()
    }

    private fun appString(id: Int) = InstrumentationRegistry.getInstrumentation().targetContext.getString(id)
}

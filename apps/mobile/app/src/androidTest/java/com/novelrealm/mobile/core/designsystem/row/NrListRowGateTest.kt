package com.novelrealm.mobile.core.designsystem.row

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import com.novelrealm.mobile.app.catalogscenes.ListFamily
import com.novelrealm.mobile.core.designsystem.motion.NrMotion
import com.novelrealm.mobile.core.designsystem.theme.NovelRealmTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class NrListRowGateTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun catalogueRowsMeetAtTheirFiftySixAndSeventyTwoDpBoundaries() {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 1f)) {
                NovelRealmTheme(motion = NrMotion.Instant) { ListFamily.example(this) }
            }
        }

        val first = compose.onNodeWithText("Mina a publié un avis").getUnclippedBoundsInRoot()
        val second = compose.onNodeWithText("Camille a partagé une citation").getUnclippedBoundsInRoot()
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("Romans de mer"))

        val unread = compose.onNodeWithText("Chapitres non lus").getUnclippedBoundsInRoot()
        val shelf = compose.onNodeWithText("Romans de mer").getUnclippedBoundsInRoot()

        assertEquals(72f, (first.bottom - first.top).value, 0.6f)
        assertEquals(56f, (unread.bottom - unread.top).value, 0.6f)
        assertEquals(first.bottom, second.top)
        assertEquals(unread.bottom, shelf.top)
    }

    @Test
    fun pinnedSectionsAndAdjacentRowsKeepTheCanvasColourAcrossTheirEdges() {
        var canvas = Color.Transparent
        compose.setContent {
            NovelRealmTheme(motion = NrMotion.Instant) {
                canvas = MaterialTheme.colorScheme.background
                Column(Modifier.testTag("group").background(canvas)) {
                    NrStickySection("Chapitres", pinned = true)
                    NrListRow(NrRowSpec("La vigie"))
                    NrListRow(NrRowSpec("Une lettre à la mer", supporting = "Chapitre 9"))
                }
            }
        }

        val pixels = compose.onNodeWithTag("group").captureToImage().toPixelMap()
        val x = pixels.width * 3 / 4
        val colors = (0 until pixels.height).map { y -> pixels[x, y].toArgb() }.toSet()
        assertEquals(setOf(canvas.toArgb()), colors)
    }
}

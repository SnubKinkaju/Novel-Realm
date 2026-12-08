package com.novelrealm.mobile.feature.reader.gif.grid

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.unit.dp
import com.novelrealm.client.model.GifResponse
import com.novelrealm.mobile.core.designsystem.lift.NrLiftState
import com.novelrealm.mobile.core.designsystem.lift.NrLiftTarget
import com.novelrealm.mobile.core.designsystem.lift.nrLift
import com.novelrealm.mobile.core.designsystem.motion.NrMotion
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.ui.gif.AnimatedGif
import com.novelrealm.mobile.core.ui.gif.GifHeartBadge
import com.novelrealm.mobile.core.ui.gif.GifRatioCache
import com.novelrealm.mobile.core.ui.gif.GifSource
import com.novelrealm.mobile.core.ui.gif.favoriteLabel
import com.novelrealm.mobile.core.ui.gif.shownGifRatio
import com.novelrealm.mobile.feature.reader.gif.picker.GifPickerAction

/** The corners of a tile, those of the approved mockup, which the kit has no token for. */
private val TileShape = RoundedCornerShape(10.dp)
private const val DEFAULT_RATIO = 4f / 3f

internal const val SEND_LABEL = "Envoyer"
internal const val MENU_LABEL = "Actions du GIF"

internal data class GifTile(val gif: GifResponse, val favorite: Boolean, val position: Int)

/** The lifted state of the grid, and where the tile sends a pick or a change of favourite. */
internal data class GifTileEvents(val lift: NrLiftState, val onAction: (GifPickerAction) -> Unit)

/**
 * A GIF of the grid, at its own proportions. A tap picks it; a long press lifts it with its menu, whose two actions
 * TalkBack also offers on the tile.
 */
@Composable
internal fun GifCell(tile: GifTile, events: GifTileEvents, appearance: NrAppearance) {
    val gif = tile.gif
    val ratio = rememberGifRatio(gif)
    val target = remember(tile, events) {
        val pick = { events.onAction(GifPickerAction.Pick(gif)) }
        val toggle = CustomAccessibilityAction(favoriteLabel(tile.favorite)) {
            events.onAction(GifPickerAction.ToggleFavorite(gif))
            true
        }

        NrLiftTarget(gif.id, SEND_LABEL, pick, MENU_LABEL, listOf(toggle, CustomAccessibilityAction(SEND_LABEL) {
            pick()
            true
        }))
    }

    val description = if (tile.favorite) "GIF ${tile.position + 1}, favori" else "GIF ${tile.position + 1}"

    Box(Modifier.fillMaxWidth().aspectRatio(ratio.value).clip(TileShape)
        .background(MaterialTheme.colorScheme.surfaceVariant).nrLift(events.lift, target)) {
        GifFace(gif, appearance.motion, description, ratio::record)

        if (tile.favorite) GifHeartBadge(favorite = true, appearance.dark, Modifier.align(Alignment.TopEnd))
    }
}

/** The GIF of a tile, or of its lifted copy, which shows it larger. */
@Composable
internal fun BoxScope.GifFace(gif: GifResponse, motion: NrMotion, description: String,
    onLoad: ((Float, Float) -> Unit)? = null) {
    AnimatedGif(GifSource(gif.url, gif.previewUrl.ifBlank { gif.url }, motion), ContentScale.Crop, description, onLoad)
}

@Composable
internal fun LiftedGif(gif: GifResponse, motion: NrMotion) {
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant)) {
        GifFace(gif, motion, "Aperçu du GIF")
    }
}

/**
 * The proportions of a GIF: those the provider gives, else those measured once it loaded, which [GifRatioCache] keeps
 * so that the grid does not jump when the GIF comes back.
 */
private class GifRatio(private val url: String, known: Float?) {
    var value by mutableFloatStateOf(shownGifRatio(known ?: GifRatioCache.ratioOf(url) ?: DEFAULT_RATIO))
        private set

    private var measured = known != null || GifRatioCache.ratioOf(url) != null

    fun record(width: Float, height: Float) {
        if (measured) return

        GifRatioCache.record(url, width, height)?.let {
            measured = true
            value = shownGifRatio(it)
        }
    }
}

@Composable
private fun rememberGifRatio(gif: GifResponse): GifRatio = remember(gif.url, gif.width, gif.height) {
    val known = if (gif.width > 0 && gif.height > 0) gif.width.toFloat() / gif.height else null

    GifRatio(gif.url, known)
}

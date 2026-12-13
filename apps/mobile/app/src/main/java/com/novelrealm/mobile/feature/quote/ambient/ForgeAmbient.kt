package com.novelrealm.mobile.feature.quote.ambient

import android.graphics.Bitmap
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import com.novelrealm.mobile.core.data.cardprint.artwork.BackdropCache
import com.novelrealm.mobile.core.data.cardprint.artwork.BlurArea
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The room around the card: its picture blurred under the night, so that the card is the only saturated thing. It
 * dims further while the words are written, [dim], as a story editor dims its canvas. The blur is made once per
 * picture and size off the main thread, a few pixels the room scales up, the last one staying until the next is ready.
 */
@Composable
internal fun ForgeAmbient(picture: Bitmap?, appearance: NrAppearance, dim: Boolean, modifier: Modifier = Modifier) {
    val colors = appearance.colors
    val veil = animateFloatAsState(if (dim) 1f else 0f, appearance.motion.effect(), label = "veil")
    var size by remember { mutableStateOf(IntSize.Zero) }
    val room by rememberRoom(picture, size)

    Box(modifier.background(colors.canvas).onSizeChanged { size = it }) {
        room?.let { image ->
            Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(Modifier.fillMaxSize().background(colors.overlay))
        }

        Box(Modifier.fillMaxSize().graphicsLayer { alpha = veil.value }.background(colors.scrim))
    }
}

/** The blur of [picture] for a room of [size], null without a picture; the cache lives as long as the room. */
@Composable
private fun rememberRoom(picture: Bitmap?, size: IntSize,
    worker: CoroutineDispatcher = Dispatchers.Default): State<ImageBitmap?> {
    val cache = remember { BackdropCache() }
    val radius = with(LocalDensity.current) { NrSpace.hero.roundToPx() }

    return produceState<ImageBitmap?>(null, picture, size, radius) {
        if (picture == null) {
            value = null
        } else if (size != IntSize.Zero) {
            value = withContext(worker) {
                cache.picture(picture, BlurArea(radius, size.width.toFloat(), size.height.toFloat(), averaged = true))
                    .asImageBitmap()
            }
        }
    }
}

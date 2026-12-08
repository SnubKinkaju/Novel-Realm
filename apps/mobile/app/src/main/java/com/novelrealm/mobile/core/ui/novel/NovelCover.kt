package com.novelrealm.mobile.core.ui.novel

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.paint
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import coil3.request.ImageRequest
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrLayout
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.designsystem.theme.NrSharedTokens
import com.novelrealm.mobile.core.designsystem.theme.NrSharedTokens.Accents
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance
import com.novelrealm.mobile.core.network.resolveImageUrl

const val COVER_RATIO_BOOK = NrLayout.coverRatio
const val COVER_RATIO_SQUARE = 1f

@Immutable
data class CoverFrame(val ratio: Float = COVER_RATIO_BOOK, val shape: Shape = NrShape.medium,
    val fallbackTitle: String? = null, val artworkKey: String? = null)

private val bindings = listOf(Accents.emerald, Accents.azure, Accents.crimson, Accents.amber, Accents.violet)

internal fun coverTone(key: String) = bindings[Math.floorMod(key.hashCode(), bindings.size)].inkLight

@Composable
fun NovelCover(coverUrl: String?, contentDescription: String?, modifier: Modifier = Modifier,
    frame: CoverFrame = CoverFrame()) =
    materialAppearance().NovelCover(coverUrl, contentDescription, modifier, frame)

@Composable
fun NrAppearance.NovelCover(coverUrl: String?, contentDescription: String?, modifier: Modifier = Modifier,
    frame: CoverFrame = CoverFrame()) {
    this.NovelArtwork(coverUrl, contentDescription, modifier.aspectRatio(frame.ratio), frame)
}

@Composable
internal fun NovelArtwork(coverUrl: String?, contentDescription: String?, modifier: Modifier = Modifier,
    frame: CoverFrame = CoverFrame()) =
    materialAppearance().NovelArtwork(coverUrl, contentDescription, modifier, frame)

@Composable
internal fun NrAppearance.NovelArtwork(coverUrl: String?, contentDescription: String?, modifier: Modifier = Modifier,
    frame: CoverFrame = CoverFrame()) {
    val url = if (coverUrl?.startsWith("android.resource://") == true) coverUrl else resolveImageUrl(coverUrl)
    val named = frame.fallbackTitle ?: contentDescription
    val title = named?.takeUnless { it.isBlank() }
    val tone = coverTone(frame.artworkKey ?: named ?: coverUrl.orEmpty())

    val mark = if (title == null) rememberVectorPainter(Icons.AutoMirrored.Outlined.MenuBook) else null
    val missing = remember(tone, mark) { BlankCoverPainter(tone, mark) }
    var failed by remember(url) { mutableStateOf(url == null) }
    val onFail: (() -> Unit)? = if (title == null) null else { { failed = true } }

    // As Mihon's MangaCover, the blank cover is a painter of the image, not a node under it: nothing is composed under
    // a loaded image, and only a cover with a title composes it, once it knows it has no image.
    Box(modifier.clip(frame.shape).clearAndSetSemantics {
        contentDescription?.let { this.contentDescription = it }
    }, contentAlignment = Alignment.BottomStart) {
        if (url == null) {
            Spacer(Modifier.matchParentSize().paint(missing))
        } else {
            CoverImage(url, tone, missing, onFail)
        }

        if (failed && title != null) {
            Text(title, Modifier.padding(NrSpace.md), color = NrSharedTokens.Light.onMedia,
                fontFamily = FontFamily.Serif, style = MaterialTheme.typography.titleMedium, maxLines = 4,
                overflow = TextOverflow.Ellipsis)
        }
    }
}

/**
 * The cover at the size of its place, which draws at once the copy in memory of the same image at another size, such
 * as the thumbnail of a list under the larger cover of a novel's page, until its own size arrives.
 */
@Composable
fun rememberCoverRequest(url: String): ImageRequest {
    val context = LocalContext.current.applicationContext

    return remember(context, url) { ImageRequest.Builder(context).data(url).placeholderMemoryCacheKey(url).build() }
}

@Composable
private fun BoxScope.CoverImage(url: String, tone: Color, missing: Painter, onFail: (() -> Unit)?) {
    val onState: ((AsyncImagePainter.State) -> Unit)? = onFail?.let { fail ->
        { state -> if (state is AsyncImagePainter.State.Error) fail() }
    }

    AsyncImage(rememberCoverRequest(url), null, Modifier.matchParentSize(),
        transform = rememberCoverStates(tone, missing), onState = onState, contentScale = ContentScale.Crop)
}

/** The blank cover while the image loads without a copy in memory, and with [missing] once it failed. */
@Composable
private fun rememberCoverStates(tone: Color, missing: Painter): (AsyncImagePainter.State) -> AsyncImagePainter.State {
    val loading = remember(tone) { BlankCoverPainter(tone) }

    return remember(loading, missing) { { state -> coverState(state, loading, missing) } }
}

private fun coverState(state: AsyncImagePainter.State, loading: Painter, missing: Painter): AsyncImagePainter.State =
    when (state) {
        is AsyncImagePainter.State.Loading -> if (state.painter == null) state.copy(painter = loading) else state
        is AsyncImagePainter.State.Error -> state.copy(painter = missing)
        else -> state
    }

private val shade = Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.52f)))
private val markTint = ColorFilter.tint(NrSharedTokens.Light.onMedia)
private const val SPINE_POSITION = 0.08f
private const val SPINE_ALPHA = 0.3f

/** The tone of a cover with its shade, its spine and, for a cover with no title, a book in its centre. */
private class BlankCoverPainter(private val tone: Color, private val mark: Painter? = null) : Painter() {
    override val intrinsicSize: Size = Size.Unspecified

    override fun DrawScope.onDraw() {
        val spine = size.width * SPINE_POSITION

        drawRect(tone)
        drawRect(shade)
        drawLine(NrSharedTokens.Light.onMedia.copy(alpha = SPINE_ALPHA), Offset(spine, 0f), Offset(spine, size.height))

        mark?.let { drawMark(it) }
    }

    private fun DrawScope.drawMark(mark: Painter) {
        val side = NrSize.iconAction.toPx()

        translate((size.width - side) / 2, (size.height - side) / 2) {
            with(mark) { draw(Size(side, side), colorFilter = markTint) }
        }
    }
}

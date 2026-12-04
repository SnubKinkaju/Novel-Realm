package com.novelrealm.mobile.core.ui.novel

import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.novelrealm.mobile.core.network.resolveImageUrl

const val COVER_RATIO_BOOK = 2f / 3f
const val COVER_RATIO_SQUARE = 1f

private const val PLACEHOLDER_ARGB = 0x1F888888
private val DEFAULT_CORNER = 12.dp

@Immutable
data class CoverFrame(
    val ratio: Float = COVER_RATIO_BOOK,
    val shape: Shape = RoundedCornerShape(DEFAULT_CORNER),
)

@Composable
fun NovelCover(
    coverUrl: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    frame: CoverFrame = CoverFrame(),
) {
    val placeholder = remember { ColorPainter(Color(PLACEHOLDER_ARGB)) }

    AsyncImage(
        model = resolveImageUrl(coverUrl),
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        placeholder = placeholder,
        error = placeholder,
        fallback = placeholder,
        modifier = modifier
            .aspectRatio(frame.ratio)
            .clip(frame.shape),
    )
}

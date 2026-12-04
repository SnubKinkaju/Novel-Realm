package com.novelrealm.mobile.core.ui.gif

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder

private const val DEFAULT_GIF_RATIO = 4f / 3f
private const val GIF_LABEL = "GIF"
private const val FRAME_BACKGROUND_ALPHA = 0.06f
private const val BADGE_BACKGROUND_ALPHA = 0.55f
private val COMMENT_GIF_MAX_WIDTH = 240.dp
private val BADGE_TEXT_SIZE = 9.sp

internal fun gifAspectRatio(width: Int, height: Int): Float =
    if (width > 0 && height > 0) width.toFloat() / height else DEFAULT_GIF_RATIO

/**
 * The still thumbnail under the animated GIF: it fills the frame while the animation downloads, which avoids a grey
 * flash. Without a dedicated decoder Coil shows only the first frame, so the animation goes through its own loader,
 * built once per application context and only if a GIF is shown.
 */
@Composable
internal fun BoxScope.AnimatedGif(gifUrl: String, stillUrl: String, stillDescription: String? = null) {
    val context = LocalContext.current.applicationContext
    val gifLoader = remember(context) {
        ImageLoader.Builder(context)
            .components {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    add(ImageDecoderDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
            }
            .build()
    }

    AsyncImage(
        model = stillUrl,
        contentDescription = stillDescription,
        contentScale = ContentScale.Crop,
        modifier = Modifier.matchParentSize(),
    )

    AsyncImage(
        model = gifUrl,
        contentDescription = null,
        imageLoader = gifLoader,
        contentScale = ContentScale.Crop,
        modifier = Modifier.matchParentSize(),
    )
}

/**
 * A GIF in a comment thread, always animated: a still rendering made the comments feel dead, so the product accepts the
 * data cost. The frame has its ratio before loading so the thread does not jump when the image arrives.
 */
@Composable
fun CommentGif(
    gifUrl: String,
    previewUrl: String?,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .widthIn(max = COMMENT_GIF_MAX_WIDTH)
            .aspectRatio(DEFAULT_GIF_RATIO)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = FRAME_BACKGROUND_ALPHA)),
    ) {
        AnimatedGif(gifUrl = gifUrl, stillUrl = previewUrl ?: gifUrl, stillDescription = GIF_LABEL)
        GifBadge(modifier = Modifier.align(Alignment.BottomStart).padding(6.dp))
    }
}

@Composable
private fun GifBadge(modifier: Modifier = Modifier) {
    Text(
        text = GIF_LABEL,
        style = MaterialTheme.typography.labelSmall.copy(fontSize = BADGE_TEXT_SIZE),
        fontWeight = FontWeight.Bold,
        color = Color.White,
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Color.Black.copy(alpha = BADGE_BACKGROUND_ALPHA))
            .padding(horizontal = 5.dp, vertical = 2.dp),
    )
}

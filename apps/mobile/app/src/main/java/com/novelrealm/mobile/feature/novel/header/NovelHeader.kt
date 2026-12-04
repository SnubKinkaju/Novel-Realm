package com.novelrealm.mobile.ui.detail.header

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.novelrealm.mobile.data.remote.dto.catalog.NovelDetailDto
import com.novelrealm.mobile.data.remote.http.resolveImageUrl
import com.novelrealm.mobile.ui.novel.NovelCover

private val BannerBlur = 28.dp
private const val BANNER_ALPHA = 0.55f

private const val SCRIM_TOP_ALPHA = 0.15f
private const val SCRIM_MIDDLE_STOP = 0.55f
private const val SCRIM_MIDDLE_ALPHA = 0.30f
private const val SCRIM_BOTTOM_ALPHA = 0.45f

private const val FADE_START_STOP = 0.62f

private val CoverWidth = 124.dp
private val CoverElevation = 18.dp
private val CoverShape = RoundedCornerShape(12.dp)

/**
 * `Modifier.blur` blurs nothing before Android 12: a dark scrim over the banner keeps it legible without the blur, the
 * image then reading as darkened rather than broken.
 */
@Composable
fun NovelHeader(novel: NovelDetailDto, chapterCount: Int, modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxWidth()) {
        BannerBackground(coverImageUrl = novel.coverImageUrl, modifier = Modifier.matchParentSize())
        Row(
            modifier = Modifier
                .statusBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 64.dp, bottom = 22.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            // `clip = false` lets the shadow spill out of the frame, which detaches the cover from the banner.
            NovelCover(
                coverUrl = novel.coverImageUrl,
                contentDescription = novel.title,
                modifier = Modifier
                    .width(CoverWidth)
                    .shadow(elevation = CoverElevation, shape = CoverShape, clip = false),
            )

            Spacer(Modifier.width(18.dp))
            NovelSummary(novel = novel, chapterCount = chapterCount, modifier = Modifier.padding(bottom = 4.dp))
        }
    }
}

@Composable
private fun BannerBackground(coverImageUrl: String?, modifier: Modifier = Modifier) {
    Box(modifier = modifier) {
        AsyncImage(
            model = resolveImageUrl(coverImageUrl),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .blur(BannerBlur)
                .alpha(BANNER_ALPHA),
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = SCRIM_TOP_ALPHA),
                        SCRIM_MIDDLE_STOP to Color.Black.copy(alpha = SCRIM_MIDDLE_ALPHA),
                        1f to Color.Black.copy(alpha = SCRIM_BOTTOM_ALPHA),
                    ),
                ),
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        FADE_START_STOP to Color.Transparent,
                        1f to MaterialTheme.colorScheme.background,
                    ),
                ),
        )
    }
}

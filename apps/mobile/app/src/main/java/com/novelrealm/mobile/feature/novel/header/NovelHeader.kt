package com.novelrealm.mobile.feature.novel.header

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.novelrealm.client.model.NovelDetailResponse
import com.novelrealm.client.model.NovelStatus
import com.novelrealm.mobile.core.network.resolveImageUrl
import com.novelrealm.mobile.core.ui.novel.NovelCover
import java.util.Locale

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


private const val COMPLETED_LABEL = "Terminé"
private const val ONGOING_LABEL = "En cours"

private const val TITLE_MAX_LINES = 3
private const val TITLE_LINE_HEIGHT_SCALE = 1.1f
private const val META_ALPHA = 0.82f

/**
 * `Modifier.blur` blurs nothing before Android 12: a dark scrim over the banner keeps it legible without the blur, the
 * image then reading as darkened rather than broken.
 */
@Composable
fun NovelHeader(novel: NovelDetailResponse, chapterCount: Int, modifier: Modifier = Modifier) {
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

/** White rather than a theme color: the banner is dark in both themes, where a light-theme gray would not read. */
@Composable
private fun NovelSummary(novel: NovelDetailResponse, chapterCount: Int, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = novel.title,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            maxLines = TITLE_MAX_LINES,
            overflow = TextOverflow.Ellipsis,
            color = Color.White,
            lineHeight = MaterialTheme.typography.headlineMedium.fontSize * TITLE_LINE_HEIGHT_SCALE,
        )

        if (novel.author.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            MetaLine(icon = Icons.Filled.Person, text = novel.author)
        }

        val status = statusLine(novel.status, chapterCount)

        if (status.isNotEmpty()) {
            Spacer(Modifier.height(5.dp))
            MetaLine(icon = statusIcon(novel.status), text = status)
        }

        if (novel.ratingCount > 0) {
            Spacer(Modifier.height(5.dp))
            MetaLine(
                icon = Icons.Filled.Star,
                text = "%.1f · %d avis".format(Locale.getDefault(), novel.averageRating, novel.ratingCount),
                iconTint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun MetaLine(icon: ImageVector, text: String, iconTint: Color? = null) {
    val muted = Color.White.copy(alpha = META_ALPHA)

    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(15.dp), tint = iconTint ?: muted)
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** A status this version of the app does not know gets the plain book, rather than the clock of an ongoing novel. */
internal fun statusIcon(status: NovelStatus): ImageVector = when (status) {
    NovelStatus.COMPLETED -> Icons.Filled.DoneAll
    NovelStatus.ONGOING -> Icons.Filled.Schedule
    NovelStatus.UNKNOWN_DEFAULT_OPEN_API -> Icons.AutoMirrored.Filled.MenuBook
}

internal fun statusLine(status: NovelStatus, chapterCount: Int): String {
    val label = when (status) {
        NovelStatus.COMPLETED -> COMPLETED_LABEL
        NovelStatus.ONGOING -> ONGOING_LABEL
        NovelStatus.UNKNOWN_DEFAULT_OPEN_API -> null
    }

    return listOfNotNull(label, "$chapterCount ch.".takeIf { chapterCount > 0 }).joinToString(" · ")
}

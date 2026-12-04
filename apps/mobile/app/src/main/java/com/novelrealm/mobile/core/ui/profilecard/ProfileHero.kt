package com.novelrealm.mobile.core.ui.profilecard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.novelrealm.mobile.core.network.resolveImageUrl

private const val UNKNOWN_INITIAL = "?"
private const val FADE_START = 0f
private const val FADE_MIDDLE = 0.55f
private const val FADE_END = 1f
private const val FADE_MIDDLE_ALPHA = 0.35f
private const val BIO_ALPHA = 0.78f

private val BANNER_HEIGHT = 190.dp
private val AVATAR_SIZE = 112.dp
private val AVATAR_BORDER = 4.dp
private val AVATAR_OVERLAP = (-56).dp

// The avatar is moved up over the banner, which leaves an empty band below it that the identity moves up into.
private val IDENTITY_OFFSET = (-44).dp

/** The pictures of a profile, as the server stores them: relative paths, or null when the user has none. */
@Immutable
data class ProfileHeader(
    val pseudo: String,
    val bannerUrl: String?,
    val avatarUrl: String?,
)

private fun initialOf(pseudo: String): String = pseudo.take(1).uppercase().ifBlank { UNKNOWN_INITIAL }

@Composable
fun ProfileHero(header: ProfileHeader, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(BANNER_HEIGHT),
        ) {
            BannerPicture(bannerUrl = header.bannerUrl, contentDescription = null, modifier = Modifier.fillMaxSize())
            BannerFade()
        }

        AvatarFrame(size = AVATAR_SIZE, modifier = Modifier.offset(y = AVATAR_OVERLAP)) {
            AvatarPicture(avatarUrl = header.avatarUrl, pseudo = header.pseudo)
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.offset(y = IDENTITY_OFFSET),
            content = content,
        )
    }
}

@Composable
internal fun BannerPicture(bannerUrl: String?, contentDescription: String?, modifier: Modifier = Modifier) {
    val url = resolveImageUrl(bannerUrl)

    if (url != null) {
        AsyncImage(
            model = url,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier,
        )
    } else {
        val accents = listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary)
        Box(modifier = modifier.background(Brush.linearGradient(accents)))
    }
}

@Composable
internal fun AvatarFrame(size: Dp, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = modifier
            .size(size)
            .border(AVATAR_BORDER, MaterialTheme.colorScheme.background, CircleShape)
            .clip(CircleShape),
        content = content,
    )
}

@Composable
internal fun AvatarPicture(avatarUrl: String?, pseudo: String, modifier: Modifier = Modifier) {
    val url = resolveImageUrl(avatarUrl)

    if (url != null) {
        AsyncImage(
            model = url,
            contentDescription = "Photo de profil",
            contentScale = ContentScale.Crop,
            modifier = modifier.fillMaxSize(),
        )
    } else {
        Box(contentAlignment = Alignment.Center, modifier = modifier.fillMaxSize()) {
            Text(
                text = initialOf(pseudo),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

@Composable
fun ProfileBio(bio: String, modifier: Modifier = Modifier) {
    Text(
        text = bio,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onBackground.copy(alpha = BIO_ALPHA),
        textAlign = TextAlign.Center,
        modifier = modifier.padding(horizontal = 36.dp),
    )
}

@Composable
fun ProfileChip(text: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = CircleShape,
        modifier = modifier,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun BannerFade() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    FADE_START to Color.Transparent,
                    FADE_MIDDLE to MaterialTheme.colorScheme.background.copy(alpha = FADE_MIDDLE_ALPHA),
                    FADE_END to MaterialTheme.colorScheme.background,
                ),
            ),
    )
}
